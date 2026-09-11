using System;
using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Text;

internal static class ListWindows
{
    private delegate bool EnumWindowsProc(IntPtr hWnd, IntPtr lParam);
    [DllImport("user32.dll")] private static extern bool EnumWindows(EnumWindowsProc callback, IntPtr lParam);
    [DllImport("user32.dll")] private static extern int GetWindowText(IntPtr hWnd, StringBuilder text, int count);
    [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr hWnd);
    [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint processId);
    private static void Main()
    {
        EnumWindows((window, _) => {
            if (!IsWindowVisible(window)) return true;
            var title = new StringBuilder(512);
            GetWindowText(window, title, title.Capacity);
            if (title.Length == 0) return true;
            uint processId;
            GetWindowThreadProcessId(window, out processId);
            string process = "?";
            try { process = Process.GetProcessById((int)processId).ProcessName; } catch { }
            Console.WriteLine(processId + "\t" + process + "\t" + title);
            return true;
        }, IntPtr.Zero);
    }
}
