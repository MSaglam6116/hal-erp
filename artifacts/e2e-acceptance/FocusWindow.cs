using System;
using System.Runtime.InteropServices;
using System.Text;
using System.Diagnostics;

internal static class FocusWindow
{
    private delegate bool EnumWindowsProc(IntPtr hWnd, IntPtr lParam);
    [DllImport("user32.dll")] private static extern bool EnumWindows(EnumWindowsProc callback, IntPtr lParam);
    [DllImport("user32.dll")] private static extern int GetWindowText(IntPtr hWnd, StringBuilder text, int count);
    [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr hWnd);
    [DllImport("user32.dll")] private static extern bool ShowWindow(IntPtr hWnd, int command);
    [DllImport("user32.dll")] private static extern bool SetForegroundWindow(IntPtr hWnd);
    [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint processId);

    private static void Main()
    {
        EnumWindows((window, _) => {
            if (!IsWindowVisible(window)) return true;
            var title = new StringBuilder(512);
            GetWindowText(window, title, title.Capacity);
            var value = title.ToString();
            uint processId;
            GetWindowThreadProcessId(window, out processId);
            string process;
            try { process = Process.GetProcessById((int)processId).ProcessName; } catch { return true; }
            if (!value.Equals("HAL ERP", StringComparison.OrdinalIgnoreCase) || !process.Equals("electron", StringComparison.OrdinalIgnoreCase)) return true;
            ShowWindow(window, 9);
            SetForegroundWindow(window);
            Console.WriteLine(value);
            return false;
        }, IntPtr.Zero);
    }
}
