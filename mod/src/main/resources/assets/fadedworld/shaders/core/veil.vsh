#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 Mid;     // in the measures of the dome, which is Scale times as big as it was made
uniform float Scale;

out vec3 at;      // from the eye
out vec2 uv;      // once round the ring, blocks along the wall from the ground
out float gap;    // where the wall begins over the ground here, in blocks

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4((Position + Mid) * Scale, 1.0);
    at = Position + Mid;
    uv = UV0;
    gap = Color.r * 32.0 / Scale;
}
