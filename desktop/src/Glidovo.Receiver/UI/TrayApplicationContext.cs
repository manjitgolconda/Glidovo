using Glidovo.Receiver.Network;
using Glidovo.Receiver.Platform.Windows;
using Glidovo.Receiver.Security;

namespace Glidovo.Receiver.UI;

internal sealed class TrayApplicationContext : ApplicationContext
{
    private readonly NotifyIcon _tray;
    private readonly TrustedDeviceStore _trustStore;
    private readonly PairingManager _pairing;
    private readonly Win32SendInputController _input;
    private readonly HybridReceiverServer _server;
    private readonly DashboardForm _dashboard;
    private readonly List<string> _logs = [];
    private readonly object _logLock = new();

    public TrayApplicationContext()
    {
        _trustStore = new TrustedDeviceStore();
        _pairing = new PairingManager();
        _input = new Win32SendInputController();
        _server = new HybridReceiverServer(_input, _trustStore, _pairing, ApprovePairing, AppendLog);

        _dashboard = new DashboardForm(_server, _trustStore, _pairing, GetLogs);
        _server.StateChanged += OnStateChanged;

        var menu = new ContextMenuStrip();
        menu.Items.Add("Open Glidovo Dashboard", null, (_, _) => ShowDashboard());
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("Start Receiver", null, (_, _) => StartServer());
        menu.Items.Add("Stop Receiver", null, (_, _) => _server.Stop());
        menu.Items.Add("Disconnect Phone", null, (_, _) => _server.DisconnectActive());
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("Exit", null, (_, _) => ExitApp());

        _tray = new NotifyIcon
        {
            Icon = SystemIcons.Application,
            Text = $"{Program.AppName} v{Program.AppVersion}",
            ContextMenuStrip = menu,
            Visible = true
        };
        _tray.DoubleClick += (_, _) => ShowDashboard();

        StartServer();

        if (!Environment.GetCommandLineArgs().Contains("--minimized"))
        {
            ShowDashboard();
        }
    }

    private void StartServer()
    {
        try
        {
            _server.Start(HybridReceiverServer.DefaultPort);
        }
        catch (Exception ex)
        {
            AppendLog($"Failed to start receiver: {ex.Message}");
        }
    }

    private bool ApprovePairing(string deviceId, string deviceName, string remoteIp)
    {
        var approved = false;
        void Prompt()
        {
            var res = MessageBox.Show(
                _dashboard.Visible ? _dashboard : null,
                $"Allow '{deviceName}' ({remoteIp}) to control this PC with Glidovo?\n\nYou can revoke access anytime from Trusted Devices.",
                "Glidovo Pairing Approval",
                MessageBoxButtons.YesNo,
                MessageBoxIcon.Question);
            approved = res == DialogResult.Yes;
        }
        if (_dashboard.InvokeRequired) _dashboard.Invoke(Prompt); else Prompt();
        return approved;
    }

    private void OnStateChanged()
    {
        var stats = _server.GetStats();
        var tip = stats.IsConnected
            ? $"Glidovo — Connected: {stats.ConnectedDeviceName}"
            : stats.IsRunning ? $"Glidovo — Listening :{ _server.Port }" : "Glidovo — Stopped";
        _tray.Text = tip.Length > 63 ? tip[..63] : tip;
        if (_dashboard.IsHandleCreated) _dashboard.BeginInvoke(_dashboard.RefreshUi);
    }

    private void AppendLog(string message)
    {
        var line = $"[{DateTime.Now:HH:mm:ss}] {message}";
        lock (_logLock)
        {
            _logs.Add(line);
            if (_logs.Count > 200) _logs.RemoveAt(0);
        }
        if (_dashboard.IsHandleCreated) _dashboard.BeginInvoke(_dashboard.RefreshLogs);
    }

    private IReadOnlyList<string> GetLogs()
    {
        lock (_logLock) return _logs.ToList();
    }

    private void ShowDashboard()
    {
        _dashboard.RefreshUi();
        _dashboard.Show();
        _dashboard.WindowState = FormWindowState.Normal;
        _dashboard.Activate();
    }

    private void ExitApp()
    {
        _server.Dispose();
        _tray.Visible = false;
        _tray.Dispose();
        _dashboard.AllowClose = true;
        _dashboard.Close();
        ExitThread();
    }
}
