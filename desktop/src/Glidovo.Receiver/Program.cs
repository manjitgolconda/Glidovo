using Glidovo.Receiver.UI;

namespace Glidovo.Receiver;

internal static class Program
{
    public const string AppVersion = "1.1.0";
    public const string AppName = "Glidovo Desktop Receiver";
    public const string Organisation = "ManjitGolconda Labs";
    public const string Developer = "Manjit Golconda";
    public const string RepoUrl = "https://github.com/manjitgolconda/Glidovo";
    public const string LatestReleaseApiUrl = "https://api.github.com/repos/manjitgolconda/Glidovo/releases/latest";

    [STAThread]
    private static void Main()
    {
        using var mutex = new Mutex(true, "Local\\GlidovoDesktopReceiverSingleton", out var isNew);
        if (!isNew)
        {
            MessageBox.Show(
                "Glidovo Desktop Receiver is already running in the system tray.",
                AppName,
                MessageBoxButtons.OK,
                MessageBoxIcon.Information);
            return;
        }

        ApplicationConfiguration.Initialize();
        Application.Run(new TrayApplicationContext());
    }
}
