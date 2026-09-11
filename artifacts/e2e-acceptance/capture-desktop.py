from PIL import ImageGrab

ImageGrab.grab(all_screens=True).save(
    "artifacts/e2e-acceptance/screenshots/176-electron-close-guard.png"
)
