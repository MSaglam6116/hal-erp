'use strict';

const fs = require('node:fs');
const path = require('node:path');
const os = require('node:os');
const crypto = require('node:crypto');
const { execFileSync } = require('node:child_process');
const repositoryRoot = path.resolve(__dirname, '../..');

function git(root, ...args) {
  return execFileSync('git', ['-C', root, ...args], { encoding: 'utf8', windowsHide: true }).trim();
}
function sourceState(root) {
  const gitRoot = git(root, 'rev-parse', '--show-toplevel');
  const gitCommit = git(gitRoot, 'rev-parse', 'HEAD');
  if (!/^[a-f0-9]{40}$/.test(gitCommit)) throw Error('Expected a full Git commit SHA');
  const worktreeDirty = git(gitRoot, 'status', '--porcelain').length > 0;
  // Hash build/tooling inputs, not documentation or test evidence generated after a build.
  // Never serialize source/environment values into evidence.
  const files = execFileSync('git', ['-C', gitRoot, 'ls-files', '--cached', '--others', '--exclude-standard', '-z'], { windowsHide: true })
    .toString('utf8').split('\0').filter(file => file && !file.startsWith('docs/')
      && !file.includes('/src/test/') && !file.includes('/tests/') && file !== 'AGENTS.md').sort();
  const hash = crypto.createHash('sha256');
  for (const file of files) {
    hash.update(file + '\0');
    const full = path.join(gitRoot, file);
    hash.update(fs.existsSync(full) ? fs.readFileSync(full) : '<deleted>');
    hash.update('\0');
  }
  return { gitCommit, worktreeDirty, sourceSha256: hash.digest('hex') };
}
function artifactsFor(root, kind) {
  if (!['backend', 'desktop', 'all'].includes(kind)) throw Error('kind must be backend, desktop or all');
  const pom = fs.readFileSync(path.join(root, 'backend/pom.xml'), 'utf8');
  const backendVersion = /<artifactId>backend<\/artifactId>\s*<version>([^<]+)<\/version>/.exec(pom)?.[1];
  const desktop = JSON.parse(fs.readFileSync(path.join(root, 'desktop/package.json'), 'utf8'));
  if (!backendVersion || !/^[a-zA-Z0-9._-]+$/.test(backendVersion) || !/^[a-zA-Z0-9._-]+$/.test(desktop.version)) throw Error('Unsupported artifact version');
  const artifacts = [];
  if (kind !== 'desktop') artifacts.push({ path: `backend/target/backend-${backendVersion}.jar`, version: backendVersion });
  if (kind !== 'backend') {
    if (desktop.build?.artifactName !== 'HAL ERP Setup ${version}.${ext}') throw Error('Desktop artifact naming contract changed');
    artifacts.push({ path: `desktop/release/HAL ERP Setup ${desktop.version}.exe`, version: desktop.version });
  }
  return artifacts;
}
function writeOnce(output, value) {
  fs.mkdirSync(path.dirname(output), { recursive: true });
  fs.writeFileSync(output, JSON.stringify(value, null, 2) + '\n', { flag: 'wx' });
}
function begin({ root = repositoryRoot, kind = 'all', receipt, allowDirty = false }) {
  if (!receipt) throw Error('Missing --receipt');
  const state = sourceState(root);
  if (state.worktreeDirty && !allowDirty) throw Error('Release provenance requires a clean checkout; --allow-dirty labels local evidence only');
  const value = { formatVersion: 1, kind, ...state, startedAtUtc: new Date().toISOString(), artifacts: artifactsFor(root, kind) };
  writeOnce(path.resolve(root, receipt), value);
  return value;
}
async function digest(full) {
  const hash = crypto.createHash('sha256');
  for await (const chunk of fs.createReadStream(full)) hash.update(chunk);
  return hash.digest('hex');
}
function sameSource(state, recorded) {
  for (const key of ['gitCommit', 'sourceSha256', 'worktreeDirty']) {
    if (state[key] !== recorded[key]) throw Error('Checkout changed since build receipt: ' + key);
  }
}
async function generate({ root = repositoryRoot, receipt, output }) {
  if (!receipt || !output) throw Error('Missing --receipt or --output');
  const started = JSON.parse(fs.readFileSync(path.resolve(root, receipt), 'utf8'));
  if (started.formatVersion !== 1 || !Number.isFinite(Date.parse(started.startedAtUtc))) throw Error('Invalid build receipt');
  sameSource(sourceState(root), started);
  const expected = artifactsFor(root, started.kind);
  if (JSON.stringify(expected) !== JSON.stringify(started.artifacts)) throw Error('Artifact/version contract changed since build receipt');
  const artifacts = [];
  for (const artifact of expected) {
    const full = path.join(root, artifact.path);
    let stat;
    try { stat = fs.statSync(full); } catch { throw Error('Missing artifact: ' + artifact.path); }
    if (!stat.isFile() || !stat.size) throw Error('Artifact must be a nonempty regular file: ' + artifact.path);
    if (stat.mtimeMs < Date.parse(started.startedAtUtc)) throw Error('Artifact predates build receipt: ' + artifact.path);
    artifacts.push({ ...artifact, filename: path.basename(artifact.path), sha256: await digest(full), size: stat.size });
  }
  let javaVersion = null;
  try {
    const result = require('node:child_process').spawnSync('java', ['-version'], { encoding: 'utf8', windowsHide: true });
    javaVersion = /version "([a-zA-Z0-9._+-]+)"/.exec(result.stderr ?? '')?.[1] ?? null;
  } catch { /* Java need not be installed on a desktop-only build host. */ }
  const value = {
    formatVersion: 1, kind: started.kind, gitCommit: started.gitCommit,
    sourceSha256: started.sourceSha256, worktreeDirty: started.worktreeDirty,
    startedAtUtc: started.startedAtUtc, generatedAtUtc: new Date().toISOString(),
    environment: { platform: os.platform(), architecture: os.arch(), nodeVersion: process.versions.node, javaVersion },
    artifacts
  };
  // Detect source changes during hashing before recording the build.
  sameSource(sourceState(root), started);
  writeOnce(path.resolve(root, output), value);
  return value;
}
async function verify({ root = repositoryRoot, manifest }) {
  if (!manifest) throw Error('Missing --manifest');
  const record = JSON.parse(fs.readFileSync(path.resolve(root, manifest), 'utf8'));
  if (record.formatVersion !== 1 || !/^[a-f0-9]{40}$/.test(record.gitCommit) || !/^[a-f0-9]{64}$/.test(record.sourceSha256)) throw Error('Invalid provenance manifest');
  if (git(root, 'rev-parse', 'HEAD') !== record.gitCommit) throw Error('Manifest commit does not match current HEAD');
  sameSource(sourceState(root), record);
  const expected = artifactsFor(root, record.kind);
  if (!Array.isArray(record.artifacts) || record.artifacts.length !== expected.length) throw Error('Artifact set mismatch');
  for (let i = 0; i < expected.length; i++) {
    const artifact = record.artifacts[i], contract = expected[i];
    if (artifact.path !== contract.path || artifact.version !== contract.version || artifact.filename !== path.basename(contract.path)) throw Error('Artifact identity mismatch');
    const full = path.join(root, contract.path);
    let stat;
    try { stat = fs.statSync(full); } catch { throw Error('Missing artifact: ' + contract.path); }
    if (!stat.isFile() || stat.size !== artifact.size || await digest(full) !== artifact.sha256) throw Error('Artifact integrity mismatch: ' + contract.path);
  }
  return record;
}

module.exports = { begin, generate, verify, sourceState };
if (require.main === module) {
  const [command, ...args] = process.argv.slice(2);
  const options = {};
  try {
    for (let i = 0; i < args.length; i++) {
      if (args[i] === '--allow-dirty') options.allowDirty = true;
      else if (['--kind', '--receipt', '--output', '--manifest'].includes(args[i]) && args[i + 1]) options[args[i].slice(2)] = args[++i];
      else throw Error('Unknown/incomplete option: ' + args[i]);
    }
    if (!['begin', 'generate', 'verify'].includes(command)) throw Error('Usage: artifactProvenance.cjs begin|generate|verify --kind backend|desktop|all --receipt <path> --output <path> --manifest <path>');
    Promise.resolve(module.exports[command](options)).then(value => {
      console.log(`Artifact provenance ${command}: ${value.gitCommit}; ${value.worktreeDirty ? 'DIRTY local evidence' : 'clean commit'}; PASS`);
    }).catch(error => { console.error(error.message); process.exitCode = 1; });
  } catch (error) { console.error(error.message); process.exitCode = 1; }
}
