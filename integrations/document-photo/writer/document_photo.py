"""Writer-only menu/anchor adapter; no token, transport, arbitrary path or document save API."""
import json
import os
import subprocess
import threading
from pathlib import Path

import uno
import unohelper
from com.sun.star.awt import XCallback
from com.sun.star.awt.MessageBoxType import INFOBOX
from com.sun.star.frame import XDispatch, XDispatchProvider
from com.sun.star.lang import XEventListener, XInitialization
from com.sun.star.task import XJob
from com.sun.star.ui import XContextMenuInterceptor
from com.sun.star.ui.ContextMenuInterceptorAction import CONTINUE_MODIFIED, IGNORED
from com.sun.star.text.TextContentAnchorType import AS_CHARACTER

COMMAND = "vnd.linkos.document-photo:insert"
EXTENSION = "dev.linkos.document-photo"
_controllers = []


def property_value(name, value):
    result = uno.createUnoStruct("com.sun.star.beans.PropertyValue")
    result.Name, result.Value = name, value
    return result


class Completion(unohelper.Base, XCallback):
    def __init__(self, action):
        self.action = action

    def notify(self, data):
        self.action()


class Menu(unohelper.Base, XContextMenuInterceptor, XEventListener):
    def __init__(self, context, document, controller):
        self.context, self.document, self.controller = context, document, controller
        self.cancel = threading.Event()
        self.busy = False
        document.addEventListener(self)

    def disposing(self, event):
        self.cancel.set()
        if self in _controllers:
            _controllers.remove(self)
        self.document = None

    def notifyContextMenuExecute(self, event):
        if self.document is None or self.document.isReadonly():
            return IGNORED
        menu = event.ActionTriggerContainer
        for index in range(menu.getCount()):
            try:
                if menu.getByIndex(index).getPropertyValue("CommandURL") == COMMAND:
                    return IGNORED
            except Exception:
                pass
        item = menu.createInstance("com.sun.star.ui.ActionTrigger")
        item.setPropertyValue("Text", "取消插入手机照片" if self.busy else "插入手机照片")
        item.setPropertyValue("CommandURL", COMMAND)
        menu.insertByIndex(menu.getCount(), item)
        return CONTINUE_MODIFIED

    def insert(self):
        if self.busy:
            self.cancel.set()
            return
        document = self.document
        if document is None or document.isReadonly():
            return
        # The exact document Text and collapsed cursor are retained on the UNO UI thread.
        view = self.controller.getViewCursor()
        text = view.getText()
        cursor = text.createTextCursorByRange(view.getStart())
        cursor.collapseToStart()
        provider = self.context.getValueByName("/singletons/com.sun.star.deployment.PackageInformationProvider")
        package = Path(uno.fileUrlToSystemPath(provider.getPackageLocation(EXTENSION)))
        executable = package / "LinkOS.DocumentPhoto.Host.exe"
        if os.name != "nt" or not executable.is_file():
            self.report("拍照组件不可用")
            return
        callback = self.context.ServiceManager.createInstanceWithContext("com.sun.star.awt.AsyncCallback", self.context)
        self.cancel.clear()
        self.busy = True

        def worker():
            photo = None
            try:
                with subprocess.Popen([str(executable), "--photo"], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                      stderr=subprocess.DEVNULL, creationflags=subprocess.CREATE_NO_WINDOW) as child:
                    finished = threading.Event()
                    def cancel_child():
                        while not finished.is_set() and not self.cancel.wait(0.25):
                            pass
                        if self.cancel.is_set() and child.poll() is None:
                            try:
                                child.stdin.write(b"cancel\n")
                                child.stdin.flush()
                            except OSError:
                                pass
                    threading.Thread(target=cancel_child, daemon=True).start()
                    try:
                        child.wait(timeout=245)
                    except subprocess.TimeoutExpired:
                        self.cancel.set()
                        try:
                            child.wait(timeout=40)
                        except subprocess.TimeoutExpired:
                            child.kill()
                            child.wait()
                    finished.set()
                    raw = child.stdout.read(16385)
                    if child.returncode == 0 and len(raw) <= 16384:
                        photo = json.loads(raw.decode("utf-8-sig")).get("photo")
            except (OSError, ValueError):
                pass

            def finish():
                self.busy = False
                if self.cancel.is_set() or self.document is not document:
                    return
                if not photo:
                    self.report("手机拍照未完成，请检查LinkOS连接")
                    return
                try:
                    if document.isReadonly():
                        return
                    # The bridge validated this path from its own completed photo request only.
                    graphics = self.context.ServiceManager.createInstanceWithContext("com.sun.star.graphic.GraphicProvider", self.context)
                    image = graphics.queryGraphic((property_value("URL", uno.systemPathToFileUrl(photo)),))
                    shape = document.createInstance("com.sun.star.text.TextGraphicObject")
                    shape.Graphic = image
                    shape.AnchorType = AS_CHARACTER
                    size = image.Size100thMM
                    if size.Width > 0 and size.Height > 0:
                        shape.Width = min(size.Width, 17000)
                        shape.Height = int(size.Height * shape.Width / size.Width)
                    text.insertTextContent(cursor, shape, False)
                except Exception:
                    self.report("原文档不可编辑，照片已保留")
            callback.addCallback(Completion(finish), None)
        threading.Thread(target=worker, daemon=True).start()

    def report(self, text):
        if self.document is None:
            return
        try:
            window = self.controller.getFrame().getContainerWindow()
            dialog = window.getToolkit().createMessageBox(window, INFOBOX, 1, "LinkOS", text)
            dialog.execute()
            dialog.dispose()
        except Exception:
            pass


class Attach(unohelper.Base, XJob):
    def __init__(self, context):
        self.context = context

    def execute(self, arguments):
        environment = next((value.Value for value in arguments if value.Name == "Environment"), ())
        document = next((value.Value for value in environment if value.Name == "Model"), None)
        if document is not None and document.supportsService("com.sun.star.text.TextDocument"):
            controller = document.getCurrentController()
            if controller is not None and not any(menu.controller == controller for menu in _controllers):
                menu = Menu(self.context, document, controller)
                _controllers.append(menu)
                controller.registerContextMenuInterceptor(menu)
        return ()


class Dispatch(unohelper.Base, XInitialization, XDispatchProvider, XDispatch):
    def __init__(self, context):
        self.frame = None

    def initialize(self, arguments):
        self.frame = arguments[0]

    def queryDispatch(self, url, target, flags):
        return self if url.Complete == COMMAND else None

    def queryDispatches(self, descriptors):
        return tuple(self.queryDispatch(item.FeatureURL, item.FrameName, item.SearchFlags) for item in descriptors)

    def dispatch(self, url, arguments):
        if url.Complete != COMMAND or self.frame is None:
            return
        controller = self.frame.getController()
        menu = next((item for item in _controllers if item.controller == controller), None)
        if menu:
            menu.insert()

    def addStatusListener(self, listener, url):
        pass

    def removeStatusListener(self, listener, url):
        pass


g_ImplementationHelper = unohelper.ImplementationHelper()
g_ImplementationHelper.addImplementation(Attach, "dev.linkos.DocumentPhotoAttach", ("com.sun.star.task.Job",))
g_ImplementationHelper.addImplementation(Dispatch, "dev.linkos.DocumentPhotoDispatch", ("com.sun.star.frame.ProtocolHandler",))
