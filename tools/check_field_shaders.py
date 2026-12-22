#!/usr/bin/env python3
"""Compile and link the shaders of the coherent field on the desktop driver, without a window and without the game (macOS only).

The page of tools/field_preview runs them as WebGL; this runs the files as the game does: GLSL 150 on a core profile, the same
attribute places, the pairs of FieldMaterial and of the passes. It also reports uniforms that the Java side sets and no shader has.
Usage: python3 tools/check_field_shaders.py [repo root]
"""
import ctypes
import os
import re
import sys
from ctypes import POINTER, byref, c_char_p, c_int, c_uint, c_void_p, create_string_buffer

ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
DIR = os.path.join(ROOT, 'src/main/resources/assets/mio_icif/shaders/field')
JAVA = os.path.join(ROOT, 'src/main/java/com/miophas/singularity_iteration/common/client/field')
# words that some driver or a later GLSL keeps for itself; a name of ours must not be one of them
RESERVED = set('''noise1 noise2 noise3 noise4 half fixed sample samples patch filter input output common partition active superp using this
    resource cast namespace packed goto inline public static extern external interface long short double unsigned sizeof template union
    typedef enum asm class row_major buffer shared coherent volatile restrict readonly writeonly subroutine precise invariant smooth
    noperspective centroid attribute varying lowp mediump highp precision texture2D texture2DLod shadow2D ftransform fma saturate lerp
    frac hvec2 hvec3 hvec4 fvec2 fvec3 fvec4 dvec2 dvec3 dvec4 image2D'''.split())
ATTRIBUTES = [b'Position', b'Color', b'P0', b'P1', b'P2']


def read(*path):
    with open(os.path.join(*path), encoding='utf-8') as f:
        return f.read()


def context():
    gl = ctypes.CDLL('/System/Library/Frameworks/OpenGL.framework/OpenGL')
    for accelerated in ([73], []):
        attributes = (c_int * 8)(99, 0x3200, *accelerated, 0)
        pixels, count, ctx = c_void_p(), c_int(), c_void_p()
        if gl.CGLChoosePixelFormat(attributes, byref(pixels), byref(count)) == 0 and pixels.value:
            gl.CGLCreateContext.argtypes = [c_void_p, c_void_p, POINTER(c_void_p)]
            gl.CGLSetCurrentContext.argtypes = [c_void_p]
            if gl.CGLCreateContext(pixels, None, byref(ctx)) == 0 and gl.CGLSetCurrentContext(ctx) == 0:
                gl.glGetString.restype = c_char_p
                return gl
    sys.exit('no OpenGL core profile on this machine')


def log(gl, thing, program):
    text = create_string_buffer(8192)
    (gl.glGetProgramInfoLog if program else gl.glGetShaderInfoLog)(thing, 8192, None, text)
    return text.value.decode('utf-8', 'replace').strip()


def shader(gl, kind, name):
    source = read(DIR, name).replace('#include field', read(DIR, 'field.glsl')).encode('utf-8')
    s, ok = gl.glCreateShader(kind), c_int()
    gl.glShaderSource(s, 1, (c_char_p * 1)(source), None)
    gl.glCompileShader(s)
    gl.glGetShaderiv(s, 0x8B81, byref(ok))
    return s, ok.value == 1, log(gl, s, False)


def main():
    gl, bad = context(), 0
    print(gl.glGetString(0x1F01).decode(), '|', gl.glGetString(0x1F02).decode(), '| GLSL', gl.glGetString(0x8B8C).decode())
    pairs = set(re.findall(r'[A-Z_]+\("(\w+)", "(\w+)", Target', read(JAVA, 'FieldMaterial.java')))
    java = ''.join(read(JAVA, f) for f in sorted(os.listdir(JAVA)) if f.endswith('.java'))
    pairs |= set(re.findall(r'program\("(\w+)", "(\w+)"\)', java))
    vao = c_uint()
    gl.glGenVertexArrays(1, byref(vao))
    gl.glBindVertexArray(vao)
    uniforms = set()
    for vertex, fragment in sorted(pairs):
        vs, ok1, log1 = shader(gl, 0x8B31, vertex + '.vsh')
        fs, ok2, log2 = shader(gl, 0x8B30, fragment + '.fsh')
        p, ok3, count = gl.glCreateProgram(), c_int(), c_int()
        gl.glAttachShader(p, vs)
        gl.glAttachShader(p, fs)
        for i, a in enumerate(ATTRIBUTES):
            gl.glBindAttribLocation(p, i, a)
        gl.glLinkProgram(p)
        gl.glGetProgramiv(p, 0x8B82, byref(ok3))
        good = ok1 and ok2 and ok3.value == 1
        bad += not good
        gl.glGetProgramiv(p, 0x8B86, byref(count))
        for i in range(count.value):
            name, size, kind = create_string_buffer(128), c_int(), c_uint()
            gl.glGetActiveUniform(p, i, 128, None, byref(size), byref(kind), name)
            uniforms.add(name.value.decode().split('[')[0])
        lines = [x for text in (log1, log2, log(gl, p, True)) for x in text.splitlines() if 'to match BindAttributeLocation' not in x]
        print('ok  ' if good else 'FAIL', vertex, '+', fragment, *('\n     ' + x for x in lines[:6]))
    declared = set(re.findall(r'uniform \w+ (\w+)', ''.join(read(DIR, f) for f in os.listdir(DIR))))
    used = set(re.findall(r'(?:\.set\(|sampler\(\w+, )"(\w+)"', java))
    unknown, unset = sorted(used - declared), sorted(uniforms - used)
    print('set by the mod, in no shader:', unknown or 'none', '| used by a shader, never set:', unset or 'none')
    for name in sorted(os.listdir(DIR)):
        code = re.sub(r'//.*', '', read(DIR, name))
        ours = set(re.findall(r'\b(?:float|int|uint|bool|void|[iub]?vec[234]|mat[234])\s+(\w+)', code)) | set(re.findall(r',\s*(\w+)\s*(?=[=,;])', code))
        if ours & RESERVED:
            bad += 1
            print('FAIL', name, 'uses reserved names:', sorted(ours & RESERVED))
    files = {v + '.vsh' for v, _ in pairs} | {f + '.fsh' for _, f in pairs} | {'field.glsl'}
    print('files no program uses:', sorted(set(os.listdir(DIR)) - files) or 'none')
    sys.exit(1 if bad or unknown or unset else 0)


main()
