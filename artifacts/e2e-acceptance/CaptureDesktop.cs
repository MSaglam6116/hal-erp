using System.Drawing;
using System.Drawing.Imaging;
using System.Windows.Forms;

internal static class CaptureDesktop
{
    private static void Main(string[] args)
    {
        var bounds = SystemInformation.VirtualScreen;
        using (var bitmap = new Bitmap(bounds.Width, bounds.Height))
        using (var graphics = Graphics.FromImage(bitmap))
        {
            graphics.CopyFromScreen(bounds.Left, bounds.Top, 0, 0, bounds.Size);
            bitmap.Save(args[0], ImageFormat.Png);
        }
    }
}
