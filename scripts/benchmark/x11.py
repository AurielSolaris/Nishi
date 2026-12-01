"""Minimal Xlib/XTest driver for a private, window-manager-free Xvfb display."""

import ctypes as C
from ctypes.util import find_library
import os
import subprocess
import time


def bind(lib, name, result, *args):
    function = getattr(lib, name)
    function.restype, function.argtypes = result, args
    return function


P, W, I, U = C.c_void_p, C.c_ulong, C.c_int, C.c_uint
xlib = C.CDLL(find_library("X11"))
xtest = C.CDLL(find_library("Xtst"))
open_display = bind(xlib, "XOpenDisplay", P, C.c_char_p)
close_display = bind(xlib, "XCloseDisplay", I, P)
root_window = bind(xlib, "XDefaultRootWindow", W, P)
query = bind(xlib, "XQueryTree", I, P, W, C.POINTER(W), C.POINTER(W),
             C.POINTER(C.POINTER(W)), C.POINTER(U))
fetch_name = bind(xlib, "XFetchName", I, P, W, C.POINTER(P))
atom = bind(xlib, "XInternAtom", W, P, C.c_char_p, I)
property_value = bind(xlib, "XGetWindowProperty", I, P, W, W, C.c_long, C.c_long, I, W,
                      C.POINTER(W), C.POINTER(I), C.POINTER(W), C.POINTER(W), C.POINTER(P))
free = bind(xlib, "XFree", I, P)
sync = bind(xlib, "XSync", I, P, I)
focus = bind(xlib, "XSetInputFocus", I, P, W, I, W)
geometry = bind(xlib, "XGetGeometry", I, P, W, C.POINTER(W), C.POINTER(I), C.POINTER(I),
                C.POINTER(U), C.POINTER(U), C.POINTER(U), C.POINTER(U))
move_resize = bind(xlib, "XMoveResizeWindow", I, P, W, I, I, U, U)
keysym = bind(xlib, "XStringToKeysym", W, C.c_char_p)
keycode = bind(xlib, "XKeysymToKeycode", C.c_ubyte, P, W)
key_event = bind(xtest, "XTestFakeKeyEvent", I, P, U, I, W)
button_event = bind(xtest, "XTestFakeButtonEvent", I, P, U, I, W)
motion = bind(xtest, "XTestFakeMotionEvent", I, P, I, I, I, W)
get_image = bind(xlib, "XGetImage", P, P, W, I, I, U, U, W, I)
destroy_image = bind(xlib, "XDestroyImage", I, P)


class Image(C.Structure):
    _fields_ = [(name, I) for name in ("width", "height", "xoffset", "format")] + [
        ("data", P)] + [(name, I) for name in ("byte_order", "bitmap_unit", "bitmap_bit_order",
                                              "bitmap_pad", "depth", "bytes_per_line", "bits_per_pixel")]


class X11:
    def __init__(self, display):
        self.display = open_display(display.encode())
        if not self.display:
            raise RuntimeError(f"Cannot open {display}")
        self.root = root_window(self.display)
        self.net_name = atom(self.display, b"_NET_WM_NAME", 0)

    def close(self):
        close_display(self.display)

    def windows(self):
        root, parent, children, count = W(), W(), C.POINTER(W)(), U()
        query(self.display, self.root, C.byref(root), C.byref(parent), C.byref(children), C.byref(count))
        result = {}
        for index in range(count.value):
            window, name = children[index], P()
            attrs = Attributes()
            if not attributes(self.display, window, C.byref(attrs)) or attrs.map_state != 2:
                continue
            actual, fmt, size, after = W(), I(), W(), W()
            property_value(self.display, window, self.net_name, 0, 1024, 0, 0,
                           C.byref(actual), C.byref(fmt), C.byref(size), C.byref(after), C.byref(name))
            if name:
                result[window] = C.string_at(name, size.value).decode(errors="replace")
                free(name)
            elif fetch_name(self.display, window, C.byref(name)) and name:
                result[window] = C.string_at(name).decode(errors="replace")
                free(name)
            else:
                result[window] = ""
        if children:
            free(children)
        return result

    def rect(self, window):
        root, x, y = W(), I(), I()
        width, height, border, depth = U(), U(), U(), U()
        geometry(self.display, window, C.byref(root), C.byref(x), C.byref(y),
                 C.byref(width), C.byref(height), C.byref(border), C.byref(depth))
        return x.value, y.value, width.value, height.value

    def resize(self, window, width=1280, height=800):
        move_resize(self.display, window, 0, 0, width, height)
        sync(self.display, 0)

    def focus(self, window):
        focus(self.display, window, 1, 0)
        sync(self.display, 0)

    def press(self, *keys):
        codes = [keycode(self.display, keysym(key.encode())) for key in keys]
        if not all(codes):
            raise ValueError(keys)
        for code in codes:
            key_event(self.display, code, 1, 0)
        for code in reversed(codes):
            key_event(self.display, code, 0, 0)
        sync(self.display, 0)

    def type_plain(self, string):
        symbols = {" ": "space", ".": "period", "-": "minus", "/": "slash"}
        for character in string:
            self.press(symbols.get(character, character))

    def click(self, x, y):
        motion(self.display, 0, x, y, 0)
        button_event(self.display, 1, 1, 0)
        sync(self.display, 0)
        time.sleep(0.025)
        button_event(self.display, 1, 0, 0)
        sync(self.display, 0)

    def screenshot(self, x=0, y=0, width=1280, height=800):
        pointer = get_image(self.display, self.root, x, y, width, height, W(-1), 2)
        if not pointer:
            raise RuntimeError("XGetImage failed")
        try:
            image = C.cast(pointer, C.POINTER(Image)).contents
            if (image.byte_order, image.bits_per_pixel) != (0, 32):
                raise RuntimeError("Expected a little-endian 24-bit Xvfb screen")
            pixels = C.string_at(image.data, image.bytes_per_line * height)
            rgb = bytearray(width * height * 3)
            rgb[0::3], rgb[1::3], rgb[2::3] = pixels[2::4], pixels[1::4], pixels[0::4]
            return f"P6\n{width} {height}\n255\n".encode() + rgb
        finally:
            destroy_image(pointer)

    def ocr(self, *region):
        result = subprocess.run(["tesseract", "stdin", "stdout", "--psm", "11"],
                                input=self.screenshot(*region), capture_output=True, check=True,
                                env={**os.environ, "OMP_THREAD_LIMIT": "1"})
        return result.stdout.decode().casefold()


def until(check, description, timeout=25, poll=0.05):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        result = check()
        if result:
            return result
        time.sleep(poll)
    raise RuntimeError(f"Timed out waiting for {description}")

class Attributes(C.Structure):
    _fields_ = [(name, I) for name in ("x", "y", "width", "height", "border_width", "depth")] + [
        ("visual", P), ("root", W)] + [
        (name, I) for name in ("class", "bit_gravity", "win_gravity", "backing_store")] + [
        ("backing_planes", W), ("backing_pixel", W), ("save_under", I), ("colormap", W),
        ("map_installed", I), ("map_state", I), ("all_event_masks", C.c_long),
        ("your_event_mask", C.c_long), ("do_not_propagate_mask", C.c_long),
        ("override_redirect", I), ("screen", P)]


attributes = bind(xlib, "XGetWindowAttributes", I, P, W, C.POINTER(Attributes))
error_callback = C.CFUNCTYPE(I, P, P)


@error_callback
def ignore_disappearing_window(display, event):
    return 0


bind(xlib, "XSetErrorHandler", P, error_callback)(ignore_disappearing_window)
