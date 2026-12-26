#version 150

// Beyond the Wall there is no sun. The finished picture is taken apart again: what no light reaches sinks into the dark,
// what a torch, a lantern, a creature or the Wall itself lights stays. Works on top of any shader pack and without one.

uniform sampler2D Scene;
uniform sampler2D Depth;
uniform sampler2D Lights;    // block light around the player: layers of 80x80 blocks laid out 8 in a row, 64 of them
uniform mat4 Back;           // from the screen to blocks around the camera
uniform vec3 Eye;            // the camera inside the box of Lights
uniform vec3 Wall;           // the Core seen from the camera (x, z) and how far from it the Wall stands
uniform float Power;
uniform float Sight;         // 0: eyes blinded by light, 1: used to the dark
uniform float Reach;         // how many blocks an eye without a light sees through the murk
uniform float Quiet;
uniform float Blink;
uniform float Far;
uniform float Time;
uniform int LampCount;
uniform vec4 LampAt[24];     // place, reach
uniform vec4 LampColor[24];  // colour, strength

in vec2 uv;
out vec4 fragColor;

const vec3 BOX = vec3(80.0, 64.0, 80.0);

vec3 place(vec2 at) {
    vec4 p = Back * vec4(vec3(at, texture(Depth, at).r) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

float layer(vec2 xz, float y) {
    vec2 tile = vec2(mod(y, 8.0), floor(y / 8.0));
    return texture(Lights, (tile * 80.0 + clamp(xz, 0.5, 79.5)) / 640.0).r;
}

float blockLight(vec3 p) {
    vec3 q = p + Eye;
    vec3 side = min(q, BOX - q);
    float inside = clamp(min(side.x, min(side.y, side.z)) / 6.0, 0.0, 1.0);
    if (inside <= 0.0) return 0.0;
    float y = clamp(q.y - 0.5, 0.0, 62.999);
    return mix(layer(q.xz, floor(y)), layer(q.xz, floor(y) + 1.0), fract(y)) * inside;
}

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

float curve(float level) {
    return clamp(level / (4.0 - 3.0 * level) * 1.7, 0.0, 1.0);
}

/** Slow smoke: three crossing waves, -1..1. */
float smoke(vec3 w) {
    float t = Time * 0.012;
    vec3 q = w * 0.55 + vec3(t, -t * 0.6, t * 0.8);
    q += 0.8 * sin(q.yzx * 1.3 + t);
    return (sin(q.x) * sin(q.y * 1.4 + 1.0) + sin(q.z * 1.2) * sin(q.x * 1.7 - 2.0) + 0.5 * sin(q.y * 2.6 + q.z * 2.1)) / 2.5;
}

/** The light in the air at a place, and its colour. */
float airLight(vec3 p, float swirl, out vec3 color) {
    float torch = curve(clamp(blockLight(p) + swirl * 0.06, 0.0, 1.0));
    float light = torch;
    color = vec3(1.0, 0.62, 0.30) * torch;
    for (int i = 0; i < LampCount; i++) {
        float a = 1.0 - length(LampAt[i].xyz - p) / LampAt[i].w + swirl * 0.13;
        if (a <= 0.0) continue;
        a = smoothstep(0.0, 0.45, a) * LampColor[i].w;
        light = 1.0 - (1.0 - light) * (1.0 - a);
        color += LampColor[i].rgb * a * 0.6;
    }
    float beyond = length(p.xz - Wall.xy) - Wall.z;
    float shine = beyond < 0.0 ? 1.0 : exp(-beyond / 7.0);
    color += vec3(1.0, 0.72, 0.38) * shine * 0.5;
    return 1.0 - (1.0 - light) * (1.0 - shine);
}

void main() {
    vec3 c = texture(Scene, uv).rgb;
    vec2 px = 1.0 / vec2(textureSize(Depth, 0));
    vec3 p = place(uv);
    // The side of the block that is seen: the smaller step of the two on each axis stays on the same block.
    vec3 r = place(uv + vec2(px.x, 0.0)) - p, l = p - place(uv - vec2(px.x, 0.0));
    vec3 u = place(uv + vec2(0.0, px.y)) - p, d = p - place(uv - vec2(0.0, px.y));
    vec3 n = cross(dot(r, r) < dot(l, l) ? r : l, dot(u, u) < dot(d, d) ? u : d);
    float nl = length(n), dist = length(p);
    n = nl > 1e-9 ? n / nl : -p / max(dist, 0.001);
    if (dot(n, p) > 0.0) n = -n;

    float lum = dot(c, vec3(0.299, 0.587, 0.114));
    float sky = smoothstep(Far * 1.15, Far * 1.4, dist);

    // The edge of any light is not a line: the dark licks at it.
    vec3 w = p + Eye;
    float lick = sin(w.x * 0.9 + Time * 0.031) * sin(w.z * 1.1 - Time * 0.023) + 0.6 * sin((w.x - w.z) * 1.9 + w.y * 1.3 + Time * 0.047);
    float torch = clamp(blockLight(p + n * 0.5) + lick * 0.018, 0.0, 1.0);
    torch = curve(torch);
    float light = torch;
    vec3 tint = vec3(1.0, 0.88, 0.70) * torch;
    for (int i = 0; i < LampCount; i++) {
        vec3 to = LampAt[i].xyz - p;
        float far = length(to), a = 1.0 - far / LampAt[i].w + lick * 0.03;
        if (a <= 0.0) continue;
        a = a * a * (3.0 - 2.0 * a) * LampColor[i].w * (0.6 + 0.4 * max(0.0, dot(n, to / max(far, 0.01))));
        light = 1.0 - (1.0 - light) * (1.0 - a);
        tint += LampColor[i].rgb * a;
    }
    float beyond = length(p.xz - Wall.xy) - Wall.z;
    float shine = exp(-max(beyond - 1.0, 0.0) / 8.0) * 0.85;
    light = 1.0 - (1.0 - light) * (1.0 - shine);
    tint += vec3(1.0, 0.84, 0.58) * shine;
    tint /= max(max(tint.r, max(tint.g, tint.b)), 0.001);
    if (beyond < 1.0) light = 1.0, tint = vec3(1.0);

    // Without light nothing is brighter than the cap, however white it is; what was dark already hardly changes.
    float cap = mix(mix(0.08, 0.24, Sight), 0.30, Quiet);
    vec3 dark = mix(c, lum * vec3(0.84, 0.92, 1.12), 0.55) * cap / (cap + lum) * mix(1.0, 1.45, Sight);
    // The air is a little lighter than the land: hills and trees stand out against it.
    dark = mix(dark, c * mix(0.62, 0.95, Sight), max(sky, smoothstep(0.0, 1.0, dist / Far) * 0.35));
    vec3 lit = c * mix(vec3(1.0), tint, 0.4) * (1.0 + 1.3 * light * (1.0 - lum) * step(1.0, beyond));
    vec3 o = mix(dark, lit, light);
    // What shines by itself shines in the dark too.
    // Snow under the moon of a shader pack is bright too, but pale: only fire and strong colours count.
    float top = max(c.r, max(c.g, c.b)), low = min(c.r, min(c.g, c.b));
    float own = smoothstep(0.50, 0.80, top) * max(smoothstep(0.18, 0.42, (c.r - c.b) / max(top, 0.01)), smoothstep(0.45, 0.65, (top - low) / max(top, 0.01))) * (1.0 - Blink);
    o = mix(o, max(o, c), own);

    // The murk itself: thick air between the eye and the land. Light eats it away, so every light is a bubble in it.
    float way = min(dist, 40.0), clear = 1.0, before = 0.0;
    vec3 dir = p / max(dist, 0.001), murk = vec3(0.0);
    float grain = hash(gl_FragCoord.xy);
    for (int i = 0; i < 14; i++) {
        float f = (float(i) + 1.0) / 14.0, end = way * f * sqrt(f), at = mix(before, end, grain);
        vec3 a = dir * at, color;
        float swirl = smoke(a + Eye);
        float lit = airLight(a, swirl, color);
        float deep = clamp((length(a.xz - Wall.xy) - Wall.z) / 140.0, 0.0, 1.0);
        float thick = 1.6 / Reach * (1.0 + 0.7 * deep) * (1.0 + 0.45 * swirl) * smoothstep(1.0, 4.0, at)
            * exp(-max(a.y - 5.0, 0.0) / 12.0) * (1.0 - 0.8 * Quiet);
        float stop = 1.0 - exp(-thick * (1.0 - lit) * (end - before));
        murk += clear * stop * (vec3(0.038, 0.039, 0.052) * (1.0 + 0.8 * swirl) + color * 0.08);
        clear *= 1.0 - stop;
        before = end;
    }
    // Not a black screen: the nearest hills and trees are guessed, a fire and the Wall of light are seen from farther away.
    float guess = 0.20 * (1.0 - smoothstep(Reach * 1.5, Reach * 5.0, dist));
    guess = max(guess, own * 0.6 * exp(-dist / 45.0));
    if (beyond < 1.0) guess = max(guess, 0.6 * exp(-dist / 60.0));
    clear = max(clear, guess);
    // What stands in the murk not too far away shows as a darker shape in it.
    murk *= 1.0 - 0.5 * smoothstep(Reach * 0.8, Reach * 1.4, dist) * (1.0 - smoothstep(Reach * 2.0, Reach * 4.5, dist)) * step(1.0, beyond);
    o = o * clear + murk;
    o *= 1.0 - 0.85 * Blink * smoothstep(-2.0, 1.0, beyond);
    o += (hash(gl_FragCoord.xy + fract(Time) * 61.0) - 0.5) / 255.0;
    fragColor = vec4(Power < 0.0 ? vec3(dist / 40.0, fract(dist / 8.0), texture(Depth, uv).r) : mix(c, o, Power), 1.0);
}
