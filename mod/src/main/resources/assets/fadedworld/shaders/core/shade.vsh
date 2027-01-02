#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 uv;       // -1..1 over the whole piece; on the screen x goes as far as the screen is wide
out vec4 what;     // which piece, how much of it, a number of its own, how bright

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    uv = UV0;
    what = Color;
}
