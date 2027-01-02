#version 150

// The game's own shader throws away all that is fainter than a tenth, and soft light gets a hard edge.
uniform sampler2D Sampler0;

in vec2 at;
in vec4 tone;

out vec4 fragColor;

void main() {
    fragColor = texture(Sampler0, at) * tone;
}
