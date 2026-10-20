using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;
using System.Xml;
using LinkOS.DocumentPhoto;

public sealed class FakeApi : IPhotoApi {
    public readonly string Photo;
    public bool Ready = true, WrongId, WrongDevice;
    public int Stops, Copies, Begins;
    public const string Device = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    public const string Request = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
    public FakeApi(string photo) { Photo = photo; }
    public IDictionary<string, object> Call(string method, string path, object body) {
        var json = new JavaScriptSerializer(); var request = body == null ? null : json.Deserialize<Dictionary<string, object>>(json.Serialize(body));
        if (path == "/v1/status") return new Dictionary<string, object> { { "devices", new object[] { new Dictionary<string, object> { { "device_id", Device }, { "device_name", "测试手机" } } } } };
        if (path == "/v1/peripherals/request") { if (Convert.ToString(request["op"]) == "stop") { Stops++; } else { Begins++; } return new Dictionary<string, object> { { "request", Request } }; }
        if (path == "/v1/peripherals/copy-photo") { Copies++; return new Dictionary<string, object>(); }
        return new Dictionary<string, object> { { "devices", new[] { Device, Device, "invalid" } }, { "requests", new object[] { new Dictionary<string, object> {
            { "id", WrongId ? new string('c',32) : Request }, { "device", WrongDevice ? new string('d',64) : Device }, { "op", "photo" }, { "phase", Ready ? "completed" : "waiting" }, { "location", Photo }
        } } } };
    }
}
public sealed class FakeCount { public int Value = 1; public int Count { get { return Value; } } }
public sealed class FakeRange {
    public FakeDocument Document { get; set; }
    public FakeRange Duplicate { get { return new FakeRange { Document = Document }; } }
    public FakeRange InlineShapes { get { return this; } }
    public void Collapse(int where) { Document.Collapsed = where == 1; }
    public void AddPicture(string file, bool link, bool save, object range) { Document.Inserted++; Document.Thread = Thread.CurrentThread.ManagedThreadId; Document.Embedded = !link && save; }
}
public sealed class FakeSelection { public FakeRange Range { get; set; } }
public sealed class FakeWindow { public FakeSelection Selection { get; set; } public void Activate() { } }
public sealed class FakeControl { public FakeWindow Context { get; set; } }
public sealed class FakeDocument { public FakeDocument() { Windows = new FakeCount(); } public FakeCount Windows { get; set; } public bool ReadOnly { get; set; } public int ProtectionType { get { return -1; } } public int Inserted, Thread; public bool Embedded, Collapsed; }
public sealed class FakeApp { public FakeApp() { Documents = new FakeCount(); } public FakeCount Documents { get; set; } public FakeDocument ActiveDocument { get; set; } }

public static class BridgeTests {
    static int checks;
    static void Check(bool result, string name) { if (!result) throw new Exception(name); checks++; Console.WriteLine("PASS " + name); }
    static void Reject(Action action, string name) { bool rejected = false; try { action(); } catch { rejected = true; } Check(rejected, name); }
    static void Pump(Func<bool> done) { var timer = System.Diagnostics.Stopwatch.StartNew(); while (!done() && timer.ElapsedMilliseconds < 7000) { Application.DoEvents(); Thread.Sleep(10); } Check(done(), "asynchronous host work settled"); }
    [STAThread] public static int Main(string[] args) {
        try {
            string directory = args[0]; Directory.CreateDirectory(directory); string photo = Path.Combine(directory, "photo.jpg");
            using (var image = new Bitmap(64, 40)) { using (var g = Graphics.FromImage(image)) g.Clear(Color.SeaGreen); image.Save(photo, ImageFormat.Jpeg); }
            var api = new FakeApi(photo);
            Check(PhonePicker.Names(api, new[] { FakeApi.Device })[0] == "测试手机", "phone chooser uses real status field names");
            using (var session = new PhotoSession(api, TimeSpan.FromSeconds(30))) { Check(session.Devices().Length == 1, "only valid distinct ready phones"); session.Begin(FakeApi.Device); Check(session.Poll() == photo, "exact photo delivery"); session.Copy(); Check(api.Copies == 1, "explicit copy only after own completion"); }
            Check(api.Stops == 0, "completed photo is retained on disposal");
            api = new FakeApi(photo) { Ready = false }; using (var session = new PhotoSession(api, TimeSpan.FromSeconds(30))) { session.Begin(FakeApi.Device); Check(session.Poll() == null, "pending stays pending"); Reject(() => session.Copy(), "pending copy rejected"); session.Cancel(); session.Cancel(); Reject(() => session.Poll(), "late delivery rejected after cancel"); } Check(api.Stops == 1, "cancel stops own request once");
            api = new FakeApi(photo) { WrongId = true }; using (var session = new PhotoSession(api, TimeSpan.FromSeconds(30))) { session.Begin(FakeApi.Device); Reject(() => session.Poll(), "another request cannot supply image"); }
            api = new FakeApi(photo) { WrongDevice = true }; using (var session = new PhotoSession(api, TimeSpan.FromSeconds(30))) { session.Begin(FakeApi.Device); Reject(() => session.Poll(), "another phone cannot supply image"); }
            using (var session = new PhotoSession(new FakeApi(photo), TimeSpan.Zero)) { session.Begin(FakeApi.Device); Reject(() => session.Poll(), "deadline enforced"); }
            Reject(() => PhotoSession.ValidatePhoto("relative.jpg"), "relative file rejected"); Reject(() => PhotoSession.ValidatePhoto(@"\\server\share\photo.jpg"), "network file rejected");
            string broken = Path.Combine(directory, "bad.jpg"); File.WriteAllText(broken, "not an image"); Reject(() => PhotoSession.ValidatePhoto(broken), "invalid image rejected");
            foreach (string raw in new[] { "{\"action\":\"begin\",\"path\":\"x\"}", "{\"action\":\"poll\",\"action\":\"paste\"}", "{\"action\":\"run\"}" }) Reject(() => NativeHost.Read(Frame(raw)), "native action schema rejects extra/duplicate/arbitrary operations");
            Check(PhotoSession.Text(NativeHost.Read(Frame("{\"action\":\"poll\"}")), "action") == "poll", "native UTF8 length framing");
            Reject(() => NativeHost.Read(new MemoryStream(new byte[] { 255, 255, 255, 255 })), "oversized native frame rejected");
            Reject(() => NativeHost.Read(new MemoryStream(new byte[] { 10, 0, 0, 0, 123 })), "truncated native frame rejected");
            Client(directory);
            Office(photo, false, false); Office(photo, true, false); Office(photo, false, true);
            Console.WriteLine("Document bridge checks: " + checks); return 0;
        } catch (Exception error) { Console.Error.WriteLine(error); return 1; }
    }
    static MemoryStream Frame(string json) { byte[] bytes = Encoding.UTF8.GetBytes(json); var stream = new MemoryStream(); stream.Write(BitConverter.GetBytes(bytes.Length), 0, 4); stream.Write(bytes, 0, bytes.Length); stream.Position = 0; return stream; }
    static void Client(string directory) {
        string token = new string('1', 64); var endpoint = new TcpListener(IPAddress.Loopback, 0); endpoint.Start(); int port = ((IPEndPoint)endpoint.LocalEndpoint).Port; endpoint.Stop();
        var json = new JavaScriptSerializer(); string manifest = Path.Combine(directory, "local-api.json");
        File.WriteAllText(manifest, json.Serialize(new { version = 1, pid = 1, base_url = "http://127.0.0.1:" + port, token_dpapi = Convert.ToBase64String(ProtectedData.Protect(Encoding.ASCII.GetBytes(token), null, DataProtectionScope.CurrentUser)) }));
        using (var server = new HttpListener()) {
            server.Prefixes.Add("http://127.0.0.1:" + port + "/"); server.Start();
            var response = Task.Run(() => { var context = server.GetContext(); bool correct = context.Request.Headers["Authorization"] == "Bearer " + token && context.Request.RawUrl == "/v1/peripherals"; byte[] bytes = Encoding.UTF8.GetBytes("{\"ok\":true}"); context.Response.ContentLength64 = bytes.Length; context.Response.OutputStream.Write(bytes, 0, bytes.Length); context.Response.Close(); return correct; });
            Check((bool)new LocalPhotoApi(directory).Call("GET", "/v1/peripherals", null)["ok"] && response.Result, "actual loopback HTTP uses current-user DPAPI bearer");
        }
        File.WriteAllText(manifest, "{\"version\":1,\"pid\":1,\"base_url\":\"https://example.com\"}"); Reject(() => new LocalPhotoApi(directory).Call("GET", "/v1/peripherals", null), "nonloopback descriptor rejected before credentials");
        File.Delete(manifest);
    }
    static void Office(string photo, bool close, bool cancel) {
        int uiThread = Thread.CurrentThread.ManagedThreadId; var api = new FakeApi(photo) { Ready = false }; var doc = new FakeDocument(); var errors = new List<string>();
        var addin = new OfficeAddin(() => api, text => errors.Add(text)); Array custom = new object[0];
        addin.OnConnection(new FakeApp { ActiveDocument = doc }, 0, null, ref custom);
        var xml = new XmlDocument(); xml.LoadXml(addin.GetCustomUI("Microsoft.Word.Document")); Check(xml.GetElementsByTagName("contextMenu").Count == 5 && xml.GetElementsByTagName("menu").Count == 0, "Office text/list/table/cell menus use top-level commands");
        var control = new FakeControl { Context = new FakeWindow { Selection = new FakeSelection { Range = new FakeRange { Document = doc } } } };
        addin.InsertPhoto(control); Pump(() => api.Begins == 1);
        if (close) doc.Windows.Value = 0;
        if (cancel) addin.InsertPhoto(control);
        api.Ready = true; Pump(() => addin.GetLabel(control) == "插入手机照片");
        if (close || cancel) Check(doc.Inserted == 0, "closed/cancelled target receives no late image");
        else Check(doc.Inserted == 1 && doc.Thread == uiThread && doc.Embedded && doc.Collapsed, "original collapsed range embeds once on host STA");
        if (cancel) Check(api.Stops == 1, "Office cancel releases matching phone request");
        addin.OnDisconnection(0, ref custom);
    }
}
