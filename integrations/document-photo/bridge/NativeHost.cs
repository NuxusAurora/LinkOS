using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;

namespace LinkOS.DocumentPhoto {
    public static class NativeHost {
        public const string ExtensionOrigin = "chrome-extension://nlaamhlhfpnolpmeoodlagohihmejaip/";
        static readonly JavaScriptSerializer Json = new JavaScriptSerializer { MaxJsonLength = 16384 };
        [STAThread] public static int Main(string[] args) {
            return Run(args, () => new LocalPhotoApi(LocalPhotoApi.DefaultDirectory));
        }
        public static int Run(string[] args, Func<IPhotoApi> createApi) {
            if (args.Length >= 1 && args[0] == "--photo") return Cli(args, createApi);
            if (args.Length == 0 || args[0] != ExtensionOrigin || args.Length > 2 || (args.Length == 2 && !Regex.IsMatch(args[1], @"\A--parent-window=[0-9]+\z"))) return 2;
            PhotoSession session = null; BrowserTarget target = null; string photo = null;
            using (var input = Console.OpenStandardInput()) using (var output = Console.OpenStandardOutput()) {
                try {
                    while (true) {
                        var request = Read(input); if (request == null) break;
                        try {
                            if (request.Count != 1 || !request.ContainsKey("action")) throw new InvalidOperationException("无效的照片操作");
                            switch (PhotoSession.Text(request, "action")) {
                                case "begin":
                                    if (session != null) throw new InvalidOperationException("本次拍照已开始");
                                    target = new BrowserTarget();
                                    var api = createApi();
                                    session = new PhotoSession(api, TimeSpan.FromMinutes(4));
                                    string device = PhonePicker.Select(api, session.Devices());
                                    if (device == null) throw new OperationCanceledException();
                                    session.Begin(device); Write(output, new { phase = "waiting" }); break;
                                case "poll":
                                    if (session == null) throw new InvalidOperationException("拍照尚未开始");
                                    photo = session.Poll(); Write(output, new { phase = photo == null ? "waiting" : "ready" }); break;
                                case "paste":
                                    if (session == null || photo == null || target == null) throw new InvalidOperationException("照片尚未就绪");
                                    target.Paste(session, photo); Write(output, new { phase = "submitted" }); return 0;
                                case "cancel": Write(output, new { phase = "cancelled" }); return 0;
                                default: throw new InvalidOperationException("无效的照片操作");
                            }
                        } catch (Exception error) {
                            Write(output, new { phase = "failed", error = error is InvalidOperationException || error is TimeoutException ? error.Message : "无法完成手机拍照，请检查LinkOS连接" }); return 1;
                        }
                    }
                } finally { if (session != null) session.Dispose(); }
            }
            return 0;
        }
        // Writer starts an owned child, receives only its matching photo, and terminates it on cancellation.
        static int Cli(string[] args, Func<IPhotoApi> createApi) {
            if (args.Length != 1) return 2;
            using (var cancel = new ManualResetEvent(false)) using (var session = new PhotoSession(createApi(), TimeSpan.FromMinutes(4))) {
                Task.Run(() => { try { Console.ReadLine(); cancel.Set(); } catch { } });
                try {
                    var api = createApi();
                    string device = PhonePicker.Select(api, session.Devices()); if (device == null) return 1;
                    session.Begin(device);
                    while (true) {
                        string photo = session.Poll();
                        if (photo != null) { Console.OutputEncoding = new UTF8Encoding(false); Console.WriteLine(Json.Serialize(new { photo = photo })); return 0; }
                        // The parent can cancel without killing the child before its stop request.
                        if (cancel.WaitOne(400)) return 1;
                    }
                } catch { Console.WriteLine("{\"error\":\"手机拍照未完成\"}"); return 1; }
            }
        }
        public static IDictionary<string, object> Read(Stream input) {
            byte[] header = new byte[4]; int first = input.ReadByte(); if (first < 0) return null; header[0] = (byte)first;
            Exact(input, header, 1, 3); uint length = BitConverter.ToUInt32(header, 0);
            if (length == 0 || length > 16384) throw new InvalidDataException("Native message size");
            byte[] data = new byte[length]; Exact(input, data, 0, data.Length);
            string raw = new UTF8Encoding(false, true).GetString(data);
            var match = Regex.Match(raw, "\\A\\s*\\{\\s*\"action\"\\s*:\\s*\"(begin|poll|paste|cancel)\"\\s*\\}\\s*\\z");
            if (!match.Success) throw new InvalidDataException("Native action schema");
            return new Dictionary<string, object> { { "action", match.Groups[1].Value } };
        }
        static void Exact(Stream input, byte[] bytes, int offset, int count) { while (count > 0) { int n = input.Read(bytes, offset, count); if (n <= 0) throw new EndOfStreamException(); offset += n; count -= n; } }
        static void Write(Stream output, object value) { byte[] bytes = Encoding.UTF8.GetBytes(Json.Serialize(value)); byte[] header = BitConverter.GetBytes(bytes.Length); output.Write(header, 0, 4); output.Write(bytes, 0, bytes.Length); output.Flush(); }
    }
}
