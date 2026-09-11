using System;
using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Windows.Forms;

internal static class SendElectronHotkey
{
    private delegate bool EnumWindowsProc(IntPtr hWnd, IntPtr lParam);
    [DllImport("user32.dll")] private static extern bool EnumWindows(EnumWindowsProc callback, IntPtr lParam);
    [DllImport("user32.dll")] private static extern int GetWindowText(IntPtr hWnd, StringBuilder text, int count);
    [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr hWnd);
    [DllImport("user32.dll")] private static extern bool ShowWindow(IntPtr hWnd, int command);
    [DllImport("user32.dll")] private static extern bool SetForegroundWindow(IntPtr hWnd);
    [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint processId);

    private static void Main(string[] args)
    {
        var keys = args.Length == 0 ? "%{F4}" : args[0];
        EnumWindows((window, _) => {
            if (!IsWindowVisible(window)) return true;
            var title = new StringBuilder(512);
            GetWindowText(window, title, title.Capacity);
            uint processId;
            GetWindowThreadProcessId(window, out processId);
            string process;
            try { process = Process.GetProcessById((int)processId).ProcessName; } catch { return true; }
            if (title.ToString() != "HAL ERP" || process != "electron") return true;
            ShowWindow(window, 9);
            SetForegroundWindow(window);
            Thread.Sleep(300);
            SendKeys.SendWait(keys);
            return false;
        }, IntPtr.Zero);
    }
}
