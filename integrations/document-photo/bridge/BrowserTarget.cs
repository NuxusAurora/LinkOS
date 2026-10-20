using System;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace LinkOS.DocumentPhoto {
    public sealed class BrowserTarget {
        readonly IntPtr window;
        readonly uint process;
        readonly long started;
        [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();
        [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr window, out uint process);
        [DllImport("user32.dll")] static extern bool IsWindow(IntPtr window);
        [DllImport("user32.dll")] static extern short GetAsyncKeyState(int key);
        [DllImport("user32.dll")] static extern uint GetClipboardSequenceNumber();
        [DllImport("user32.dll", SetLastError = true)] static extern uint SendInput(uint count, INPUT[] inputs, int size);
        [StructLayout(LayoutKind.Sequential)] struct INPUT { public uint type; public INPUTUNION value; }
        [StructLayout(LayoutKind.Explicit)] struct INPUTUNION { [FieldOffset(0)] public KEYBDINPUT key; [FieldOffset(0)] public MOUSEINPUT mouse; }
        [StructLayout(LayoutKind.Sequential)] struct KEYBDINPUT { public ushort code, scan; public uint flags, time; public UIntPtr extra; }
        [StructLayout(LayoutKind.Sequential)] struct MOUSEINPUT { public int x, y; public uint data, flags, time; public UIntPtr extra; }
        public BrowserTarget() {
            window = GetForegroundWindow(); GetWindowThreadProcessId(window, out process);
            using (var p = Process.GetProcessById((int)process)) {
                if (p.ProcessName != "chrome" && p.ProcessName != "msedge") throw new InvalidOperationException("请从Chrome或Edge文档中发起拍照");
                started = p.StartTime.ToUniversalTime().Ticks;
            }
        }
        void Check() {
            uint current; GetWindowThreadProcessId(window, out current);
            if (!IsWindow(window) || GetForegroundWindow() != window || current != process) throw new InvalidOperationException("原文档窗口已切换，照片已保留");
            using (var p = Process.GetProcessById((int)process)) if (p.StartTime.ToUniversalTime().Ticks != started) throw new InvalidOperationException("原浏览器已关闭");
            foreach (int key in new[] { 0x10, 0x11, 0x12, 0x5b, 0x5c }) if ((GetAsyncKeyState(key) & 0x8000) != 0) throw new InvalidOperationException("请松开键盘修饰键后重试");
        }
        static INPUT Key(ushort code, bool release) { return new INPUT { type = 1, value = new INPUTUNION { key = new KEYBDINPUT { code = code, flags = release ? 2u : 0u } } }; }
        public void Paste(PhotoSession session, string photo) {
            Check(); session.Copy(); uint sequence = GetClipboardSequenceNumber();
            var files = Clipboard.GetFileDropList();
            if (files.Count != 1 || !String.Equals(Path.GetFullPath(files[0]), photo, StringComparison.OrdinalIgnoreCase)) throw new InvalidOperationException("图片剪贴板已变化，未自动粘贴");
            Check();
            if (GetClipboardSequenceNumber() != sequence) throw new InvalidOperationException("剪贴板已变化，未自动粘贴");
            var inputs = new[] { Key(0x11, false), Key(0x56, false), Key(0x56, true), Key(0x11, true) };
            if (SendInput((uint)inputs.Length, inputs, Marshal.SizeOf(typeof(INPUT))) != inputs.Length) {
                // Key-up cannot insert data; avoid leaving a modifier down after a partial injection.
                SendInput(2, new[] { Key(0x56, true), Key(0x11, true) }, Marshal.SizeOf(typeof(INPUT)));
                throw new InvalidOperationException("编辑器未接受粘贴，照片已复制");
            }
        }
    }
}
