#version 150

// What a player of act 1 does with the shadow, all drawn here: the pool one becomes, the torn shapes of a slip, the frost of the night.
// 0 the pool on the ground, 1 the smoke round the eyes inside it, 2 a shape left behind, 3 the rush before the eyes, 4 frost round the eyes, 5 frost round the body

uniform float Time;

in vec2 uv;
in vec4 what;
out vec4 fragColor;

const float TAU = 6.2831853;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

float cloud(vec2 p) {
    return noise(p) * 0.55 + noise(p * 2.1 + 7.0) * 0.28 + noise(p * 4.3 - 3.0) * 0.17;
}

vec2 turn(vec2 p, float a) {
    float c = cos(a), s = sin(a);
    return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
}

float soft(float a, float b, float x) {
    return smoothstep(a, b, x);
}

const vec3 NIGHT = vec3(0.022, 0.012, 0.050), VIOLET = vec3(0.50, 0.28, 0.95), PALE = vec3(0.86, 0.80, 1.0), ICE = vec3(0.62, 0.86, 1.0);

vec4 pool(float k, float own) {
    float r = length(uv);
    vec2 q = turn(uv, r * 2.6 - Time * 0.9);                                 // it turns slowly into itself
    float arms = cloud(q * 3.2 + own * 20.0), edge = 0.60 * k + 0.30 * k * (cloud(uv / max(r, 0.001) * 2.4 + vec2(Time * 0.3, own * 9.0)) - 0.35);
    edge += 0.16 * k * pow(max(0.0, sin(atan(uv.y, uv.x) * 7.0 + Time * 0.8 + own * 6.0)), 6.0);          // fingers that feel their way
    float body = soft(edge + 0.02, edge - 0.10, r), rim = soft(0.13, 0.0, abs(r - edge + 0.05));
    vec3 c = mix(NIGHT, VIOLET * 0.55, pow(arms, 3.0) * 1.3 * body);
    c += VIOLET * rim * (0.45 + 0.55 * cloud(q * 5.0 - Time));
    // two eyes look up out of it
    vec2 e = vec2(abs(uv.x) - 0.15, uv.y + 0.05);
    float lid = soft(0.02, 0.10, abs(fract(Time * 0.23 + own) - 0.5)) * soft(0.75, 1.0, k);
    c += PALE * soft(0.075, 0.03, length(e * vec2(1.0, 1.9 / max(lid, 0.08)))) * 1.1 * soft(0.7, 1.0, k);
    return vec4(c, max(body * 0.94, rim * 0.6) * soft(0.0, 0.2, k));
}

vec4 smoke(float k) {
    vec2 p = uv;
    float r = length(p * vec2(0.66, 1.0));
    vec2 to = turn(p / max(r, 0.001), sin(r * 3.0 - Time * 0.4) * 0.35);
    float n = cloud(to * 2.0 + vec2(0.0, 30.0) + to.yx * (r * 0.9 - Time * 0.28)), lick = cloud(to * (4.5 - r) * 1.3 + vec2(Time * 0.35, 11.0));
    float in_ = mix(1.75, 0.94, k) + 0.55 * (n - 0.5) + 0.18 * (lick - 0.5);
    float dark = soft(in_ - 0.12, in_ + 0.34, r), rim = soft(0.16, 0.0, abs(r - in_));
    // from so low the ground is very near: it lies over the lower edge
    float floor_ = soft(-0.45, -1.15, p.y + 0.25 * (n - 0.5)) * k;
    dark = max(dark, floor_);
    vec3 c = NIGHT * 0.8 + VIOLET * rim * 0.42 * (0.4 + lick);
    c += VIOLET * 0.10 * dark * n;
    return vec4(c, clamp(dark * 0.95 + rim * 0.30, 0.0, 0.96) * soft(0.0, 0.3, k));
}

/** How far outside of somebody who runs: a head, a leaning body, two legs, one arm. */
float figure(vec2 p) {
    float d = length(p - vec2(0.13, 0.66)) - 0.17;
    vec2 a = vec2(0.08, 0.42), b = vec2(-0.05, -0.05);
    d = min(d, length(p - a - (b - a) * clamp(dot(p - a, b - a) / dot(b - a, b - a), 0.0, 1.0)) - 0.17);
    vec2 f = vec2(0.26, -0.72), g = vec2(-0.40, -0.66), h = vec2(0.36, 0.20);
    d = min(d, length(p - b - (f - b) * clamp(dot(p - b, f - b) / dot(f - b, f - b), 0.0, 1.0)) - 0.09);
    d = min(d, length(p - b - (g - b) * clamp(dot(p - b, g - b) / dot(g - b, g - b), 0.0, 1.0)) - 0.09);
    d = min(d, length(p - a - (h - a) * clamp(dot(p - a, h - a) / dot(h - a, h - a), 0.0, 1.0)) - 0.07);
    return d;
}

vec4 ghost(float k, float own) {
    // torn into rags that the slip has drawn out backwards
    float row = noise(vec2(uv.y * 9.0, own * 30.0)), pull = (0.15 + 1.1 * row * row) * (1.3 - k);
    vec2 p = uv;
    float d = 9.0;
    for (int i = 0; i < 5; i++) d = min(d, figure(p + vec2(pull * float(i) * 0.25, 0.0)) + float(i) * 0.035);
    float n = cloud(vec2(uv.x * 3.0 + Time * 2.0, uv.y * 8.0) + own * 40.0), body = soft(0.05, -0.05, d + (n - 0.45) * 0.30 * (1.25 - k));
    float rim = soft(0.10, 0.0, abs(d + 0.01)) * body;
    vec3 c = mix(NIGHT, VIOLET * 0.7, n * (1.0 - k) + rim * 0.9);
    c += PALE * soft(0.035, 0.012, length((uv - vec2(0.20, 0.67)) * vec2(0.8, 1.6))) * k;
    return vec4(c, body * k * 0.92);
}

vec4 rush(float k) {
    float r = length(uv * vec2(0.8, 1.0)), a = atan(uv.y, uv.x);
    float line = noise(vec2(a * 26.0, 3.0)) * noise(vec2(a * 61.0, r * 1.2 - Time * 9.0));
    float s = soft(0.34, 0.62, line) * soft(0.35, 1.2, r);
    vec3 c = mix(VIOLET, PALE, soft(0.5, 0.8, line));
    float dark = soft(0.75, 1.6, r) * 0.7;
    return vec4(mix(NIGHT, c, s), clamp(s * 0.75 + dark, 0.0, 0.9) * k);
}

/** The distance to the nearest and the next of scattered points: cracks between flakes of ice. */
vec3 flakes(vec2 p) {
    vec2 i = floor(p);
    float one = 9.0, two = 9.0, id = 0.0;
    for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) {
        vec2 c = i + vec2(x, y), q = c + vec2(hash(c), hash(c + 31.7)) - p;
        float d = length(q);
        if (d < one) {
            two = one;
            one = d;
            id = hash(c + 5.0);
        } else two = min(two, d);
    }
    return vec3(one, two, id);
}

vec4 frost(float k) {
    // it thaws from the middle to the edge: so one sees how much is left
    vec2 p = uv;
    vec2 wide = vec2(max(1.0, abs(what.a * 4.0)), 1.0);
    float rim = max(abs(p.x) / wide.x, abs(p.y));
    float from = mix(1.02, 0.60, k);
    vec3 f = flakes(p * 5.0 + cloud(p * 3.0)), g = flakes(p * 15.0);
    float grown = soft(from - 0.10, from + 0.35, rim + (f.z - 0.5) * 0.30 + (g.z - 0.5) * 0.12);
    float crack = soft(0.07, 0.0, f.y - f.x), fine = soft(0.10, 0.0, g.y - g.x);
    float feather = pow(noise(vec2((p.x + p.y) * 30.0, (p.x - p.y) * 6.0)), 2.0);
    float glint = pow(0.5 + 0.5 * sin(Time * 1.7 + f.z * 40.0), 12.0);
    vec3 c = mix(vec3(0.16, 0.20, 0.46), ICE, 0.25 + 0.55 * f.z * feather) + ICE * crack * 0.55 + PALE * fine * 0.25 + PALE * glint * 0.35;
    float al = grown * (0.20 + 0.25 * feather + 0.45 * crack + 0.20 * fine + 0.25 * glint) + soft(0.8, 1.15, rim) * 0.25 * soft(0.0, 0.2, k);
    return vec4(c, clamp(al, 0.0, 0.85) * soft(0.0, 0.12, k));
}

vec4 cold(float k, float own) {
    float al = 0.0;
    vec3 c = vec3(0.0);
    for (int i = 0; i < 14; i++) {                                           // flakes that wind round the body and up
        float n = float(i), life = fract(n * 0.618 + Time * 0.22), a = n * 2.4 + Time * (1.1 + 0.3 * hash(vec2(n, own)));
        vec2 at = vec2(cos(a) * (0.62 - 0.18 * life), -0.95 + 1.9 * life), q = turn(uv - at, a * 1.3);
        float size = 0.055 + 0.05 * hash(vec2(n, 3.0)), r = length(q) / size, t = atan(q.y, q.x);
        float star = soft(0.16, 0.0, abs(sin(t * 3.0)) * r * 0.5) * soft(1.0, 0.75, r) + soft(0.28, 0.1, r);
        float s = star * sin(life * 3.1416) * (0.45 + 0.55 * soft(-0.3, 0.4, sin(a)));
        al = max(al, s);
        c = max(c, mix(ICE, PALE, hash(vec2(n, 8.0))) * s);
    }
    float shell = soft(0.26, 0.0, abs(length(uv * vec2(1.35, 0.95)) - 0.74)) * soft(0.42, 0.75, cloud(uv * 3.0 + vec2(0.0, -Time * 0.7)));
    return vec4(mix(vec3(0.30, 0.52, 1.0), c / max(al, 0.05), min(1.0, al * 2.0)), clamp(al + shell * 0.5, 0.0, 1.0) * k);
}

void main() {
    int kind = int(what.r * 255.0 + 0.5);
    float k = what.g, own = what.b;
    vec4 o = kind == 0 ? pool(k, own) : kind == 1 ? smoke(k) : kind == 2 ? ghost(k, own) : kind == 3 ? rush(k) : kind == 4 ? frost(k) : cold(k, own);
    if (o.a < 0.004) discard;
    fragColor = vec4(min(o.rgb, 1.2), o.a);
}
