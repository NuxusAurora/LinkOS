// Test-only executable. It cannot be shipped as the production Native Host.
using System;
using System.Collections.Generic;
using System.Collections.Specialized;
using System.Drawing;
using System.IO;
using System.Web.Script.Serialization;
using System.Windows.Forms;
using System.Diagnostics;
using System.Runtime.InteropServices;
using LinkOS.DocumentPhoto;

public sealed class NativeTestApi : IPhotoApi {
    readonly string directory = AppDomain.CurrentDomain.BaseDirectory;
    const string Device = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    const string Request = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
    public IDictionary<string, object> Call(string method, string path, object body) {
        var json = new JavaScriptSerializer(); var request = body == null ? null : json.Deserialize<Dictionary<string, object>>(json.Serialize(body));
        string photo = Path.Combine(directory, "photo.jpg");
        if (path == "/v1/peripherals/request") {
            File.WriteAllText(Path.Combine(directory, Convert.ToString(request["op"]) == "stop" ? "stopped" : "begun"), "1");
            return new Dictionary<string, object> { { "request", Request } };
        }
        if (path == "/v1/peripherals/copy-photo") {
            using (var bitmap = new Bitmap(photo)) {
                string clipboardFile = File.Exists(Path.Combine(directory, "wrong-clipboard")) ? Path.Combine(directory, "other.jpg") : photo;
                if (clipboardFile != photo) File.Copy(photo, clipboardFile, true);
                var data = new DataObject(); data.SetImage(bitmap); data.SetFileDropList(new StringCollection { clipboardFile }); Clipboard.SetDataObject(data, true);
            }
            if (File.Exists(Path.Combine(directory, "focus-change"))) { var form = new Form { Text = "LinkOS isolated focus test" }; form.Show(); form.Activate(); }
            File.WriteAllText(Path.Combine(directory, "copied"), "1"); return new Dictionary<string, object>();
        }
        return new Dictionary<string, object> { { "devices", new[] { Device } }, { "requests", new object[] { new Dictionary<string, object> {
            { "id", Request }, { "device", Device }, { "op", "photo" }, { "phase", File.Exists(Path.Combine(directory, "ready")) ? "completed" : "waiting" }, { "location", photo }
        } } } };
    }
}
public static class NativeTestHost {
    [DllImport("user32.dll")] static extern bool SetForegroundWindow(IntPtr window);
    [DllImport("user32.dll")] static extern bool ShowWindow(IntPtr window, int command);
    [DllImport("user32.dll")] static extern bool GetWindowRect(IntPtr window, out RECT rect);
    [DllImport("user32.dll")] static extern bool SetCursorPos(int x, int y);
    [DllImport("user32.dll")] static extern bool GetCursorPos(out POINT point);
    [DllImport("user32.dll")] static extern bool SetProcessDPIAware();
    [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] static extern uint SendInput(uint count, INPUT[] inputs, int size);
    [StructLayout(LayoutKind.Sequential)] struct RECT { public int left, top, right, bottom; }
    [StructLayout(LayoutKind.Sequential)] struct POINT { public int x, y; }
    [StructLayout(LayoutKind.Sequential)] struct INPUT { public uint type; public MOUSE input; }
    [StructLayout(LayoutKind.Sequential)] struct MOUSE { public int x, y; public uint data, flags, time; public UIntPtr extra; }
    [STAThread] public static int Main(string[] args) {
        if (args.Length == 2 && args[0] == "--activate-browser") {
            using (var process = Process.GetProcessById(Int32.Parse(args[1]))) {
                if ((process.ProcessName != "chrome" && process.ProcessName != "msedge") || !process.MainWindowTitle.Contains("LinkOS document photo test")) return 2;
                SetProcessDPIAware(); var handle = process.MainWindowHandle; ShowWindow(handle, 9);
                if (SetForegroundWindow(handle)) return 0;
                RECT rect; POINT previous;
                if (!GetWindowRect(handle, out rect) || !GetCursorPos(out previous) || rect.right - rect.left < 500) return 1;
                // Only the CDP-owned test browser's empty title bar, never an arbitrary application.
                int x = rect.right - 180, y = rect.top + 12; SetCursorPos(x, y);
                var input = new[] { new INPUT { input = new MOUSE { flags = 2 } }, new INPUT { input = new MOUSE { flags = 4 } } };
                SendInput(2, input, Marshal.SizeOf(typeof(INPUT))); System.Threading.Thread.Sleep(150);
                POINT current; if (GetCursorPos(out current) && current.x == x && current.y == y) SetCursorPos(previous.x, previous.y);
                return GetForegroundWindow() == handle ? 0 : 1;
            }
        }
        return NativeHost.Run(args, () => new NativeTestApi());
    }
}
