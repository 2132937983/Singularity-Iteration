// PROJECT BASTION: runs one fragment shader of the mod over a picture and its depth, as the game's post chain does, without the game. macOS only.
//   cc -O2 -Wno-deprecated-declarations -framework OpenGL -o pass pass.c
//   pass SHADER.fsh W H IN OUT [Uniform=value ...]
// IN: W*H*3 floats of colour, then W*H of depth (0 near .. 1 far), the highest row first. OUT: W*H*3 floats.
#include <OpenGL/OpenGL.h>
#include <OpenGL/gl3.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static char *text(const char *path) { FILE *f = fopen(path, "rb"); if (!f) { perror(path); exit(2); } fseek(f, 0, SEEK_END); long n = ftell(f); rewind(f); char *s = calloc(n + 1, 1); fread(s, 1, n, f); fclose(f); return s; }
static GLuint shader(GLenum kind, const char *src) {
    GLuint s = glCreateShader(kind); GLint ok; char log[4096];
    glShaderSource(s, 1, &src, 0); glCompileShader(s); glGetShaderiv(s, GL_COMPILE_STATUS, &ok); glGetShaderInfoLog(s, sizeof log, 0, log);
    if (log[0]) fprintf(stderr, "%s\n", log);
    if (!ok) exit(3);
    return s;
}
static GLuint texture(GLenum in, GLenum f, int w, int h, const float *p) {
    GLuint t; glGenTextures(1, &t); glBindTexture(GL_TEXTURE_2D, t); glTexImage2D(GL_TEXTURE_2D, 0, in, w, h, 0, f, GL_FLOAT, p);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    return t;
}
static void flip(float *p, int w, int h, int n) { int k = w * n * sizeof(float); float *t = malloc(k); for (int y = 0; y < h / 2; y++) { memcpy(t, p + y * w * n, k); memcpy(p + y * w * n, p + (h - 1 - y) * w * n, k); memcpy(p + (h - 1 - y) * w * n, t, k); } free(t); }

int main(int c, char **v) {
    if (c < 6) { fprintf(stderr, "pass SHADER W H IN OUT [Uniform=value ...]\n"); return 1; }
    int w = atoi(v[2]), h = atoi(v[3]); GLint n; CGLPixelFormatObj pf; CGLContextObj cx;
    CGLPixelFormatAttribute a[] = {kCGLPFAOpenGLProfile, (CGLPixelFormatAttribute) kCGLOGLPVersion_3_2_Core, 0};
    if (CGLChoosePixelFormat(a, &pf, &n) || !pf || CGLCreateContext(pf, 0, &cx)) { fprintf(stderr, "no OpenGL here\n"); return 4; }
    CGLSetCurrentContext(cx);
    GLuint p = glCreateProgram();
    glAttachShader(p, shader(GL_VERTEX_SHADER, "#version 150\nout vec2 texCoord; void main() { texCoord = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2); gl_Position = vec4(texCoord * 2.0 - 1.0, 0.0, 1.0); }"));
    glAttachShader(p, shader(GL_FRAGMENT_SHADER, text(v[1])));
    glLinkProgram(p); glGetProgramiv(p, GL_LINK_STATUS, &n); if (!n) { char log[4096]; glGetProgramInfoLog(p, sizeof log, 0, log); fprintf(stderr, "%s\n", log); return 3; }
    size_t px = (size_t) w * h; float *in = malloc(px * 4 * sizeof(float)); FILE *f = fopen(v[4], "rb"); if (!f || fread(in, sizeof(float), px * 4, f) != px * 4) { fprintf(stderr, "bad picture\n"); return 2; } fclose(f);
    flip(in, w, h, 3); flip(in + px * 3, w, h, 1);
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1); glPixelStorei(GL_PACK_ALIGNMENT, 1);
    GLuint colour = texture(GL_RGB32F, GL_RGB, w, h, in), depth = texture(GL_R32F, GL_RED, w, h, in + px * 3), out = texture(GL_RGBA32F, GL_RGBA, w, h, 0), fb, va;
    glGenFramebuffers(1, &fb); glBindFramebuffer(GL_FRAMEBUFFER, fb); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, out, 0);
    glGenVertexArrays(1, &va); glBindVertexArray(va); glViewport(0, 0, w, h); glUseProgram(p);
    glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, colour); glUniform1i(glGetUniformLocation(p, "DiffuseSampler"), 0); glUniform1i(glGetUniformLocation(p, "Scene"), 0);
    glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, depth); glUniform1i(glGetUniformLocation(p, "DepthSampler"), 1); glUniform1i(glGetUniformLocation(p, "SceneDepth"), 1);
    glUniform2f(glGetUniformLocation(p, "OutSize"), w, h); glUniform2f(glGetUniformLocation(p, "Size"), w, h);
    for (int i = 6; i < c; i++) { char *e = strchr(v[i], '='); if (!e) continue; *e = 0;
        if (e[1] == '@') {      // a file of 512 x 512 points, four bytes each: the blocks that have a name
            static unsigned char t[512 * 512 * 4]; FILE *g = fopen(e + 2, "rb"); if (!g || fread(t, 1, sizeof t, g) != sizeof t) { fprintf(stderr, "bad names\n"); return 2; } fclose(g);
            GLuint names; glGenTextures(1, &names); glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D, names); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 512, 512, 0, GL_RGBA, GL_UNSIGNED_BYTE, t);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
            glUniform1i(glGetUniformLocation(p, v[i]), 2); continue; }
        GLint at = glGetUniformLocation(p, v[i]); if (at < 0) { fprintf(stderr, "no uniform %s\n", v[i]); continue; }
        float m[16]; int k = 0; for (char *t = e + 1; t && k < 16; t = strchr(t, ','), t = t ? t + 1 : 0) m[k++] = atof(t);
        if (k == 16) glUniformMatrix4fv(at, 1, GL_FALSE, m); else if (k == 4) glUniform4fv(at, 1, m); else if (k == 3) glUniform3fv(at, 1, m); else if (k == 2) glUniform2fv(at, 1, m); else glUniform1f(at, m[0]); }
    glDrawArrays(GL_TRIANGLES, 0, 3); glReadPixels(0, 0, w, h, GL_RGB, GL_FLOAT, in);
    if (glGetError()) { fprintf(stderr, "OpenGL error\n"); return 5; }
    flip(in, w, h, 3); f = fopen(v[5], "wb"); fwrite(in, sizeof(float), px * 3, f); fclose(f);
    return 0;
}
