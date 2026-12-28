import os, re, subprocess, sys, time, xml.etree.ElementTree as ET

def adb(*a, out=False):
    r = subprocess.run(["adb", *a], capture_output=True)
    return r.stdout if out else None

def tap(text):
    for _ in range(5):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        xml = adb("exec-out", "cat", "/sdcard/ui.xml", out=True)
        try:
            for n in ET.fromstring(xml).iter("node"):
                if text in (n.get("text"), n.get("content-desc")):
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
                    time.sleep(4)
                    return True
        except ET.ParseError:
            pass
        adb("shell", "input", "swipe", "500", "1800", "500", "700", "300")
        time.sleep(2)
    print("NO ENCONTRADO:", text)
    return False

def shot(name):
    time.sleep(3)
    open(f"shots/{name}.png", "wb").write(adb("exec-out", "screencap", "-p", out=True))

def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(3)

PKG = "com.iliasmusic.crsos"
os.makedirs("shots", exist_ok=True)
adb("install", "app.apk")
adb("shell", "cmd", "package", "set-home-activity", f"{PKG}/.LauncherActivity")
adb("logcat", "-c")
adb("shell", "am", "start", "-W", "-n", f"{PKG}/.LauncherActivity")
time.sleep(15)
shot("01-bienvenida")
tap("Comenzar"); shot("02-configuracion")
tap("Finalizar"); time.sleep(8); shot("03-inicio")
tap("Buscar"); shot("04-busqueda"); back()
tap("Controles"); shot("05-controles"); back()
adb("shell", "am", "start", "-W", "-n", f"{PKG}/.SettingsActivity"); shot("06-ajustes")
adb("shell", "input", "keyevent", "3"); time.sleep(4)
adb("shell", "wm", "size", "2560x1600"); adb("shell", "wm", "density", "320"); time.sleep(10); shot("07-tablet")
open("shots/errores.txt", "wb").write(adb("logcat", "-d", "-b", "crash", out=True))
