#version 150

// The barrier of the light in act 1: a dome of glass that is all light, set in lines of gold like the windows of a great hall.
// From afar only the lines and a haze are seen; where somebody comes near, the panes wake up and rings run from that place.

uniform vec3 Mid;         // the middle of the dome on the ground, from the eye
uniform float Time;       // seconds
uniform float Alarm;
uniform float Fall;       // 1 while the dome draws back
uniform float Strength;

in vec3 at;
in vec2 uv;
in float gap;
out vec4 fragColor;

const float TAU = 6.2831853, RING = 30.0, BAYS = 24.0;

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

/** The same noise, but its ends meet round the ring: x is counted in `turn` cells. */
float ringNoise(vec2 p, float turn) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float l = mod(i.x, turn), r = mod(i.x + 1.0, turn);
    return mix(mix(hash(vec2(l, i.y)), hash(vec2(r, i.y)), f.x), mix(hash(vec2(l, i.y + 1.0)), hash(vec2(r, i.y + 1.0)), f.x), f.y);
}

/** A line of this width at this distance from its middle; far away it gets paler, not thinner than a dot of the screen. */
float line(float d, float width, float dot_) {
    float w = max(width, dot_);
    return (1.0 - smoothstep(w * 0.5, w * 0.5 + dot_, abs(d))) * width / w;
}

/** How far from a pointed arch: upright sides at half of `w`, from `spring` upwards two arcs that meet. */
float lancet(vec2 p, float w, float spring) {
    p.x = abs(p.x);
    return p.y < spring ? p.x - w * 0.5 : length(vec2(p.x + w * 0.5, p.y - spring)) - w;
}

float own0(vec2 id) {
    return hash(id + 7.3);
}

void main() {
    float high = at.y - Mid.y, far = length(at);
    vec2 out2 = at.xz - Mid.xz;
    float round_ = length(out2);

    // the torn edge of a gap
    float torn = gap > 0.05 ? gap + (ringNoise(vec2(uv.x * 420.0, high * 1.7 - Time * 0.9), 420.0) - 0.5) * 0.55 * min(gap, 1.0) : 0.0;
    float over = high - torn;
    if (gap > 0.05 && over < 0.0) discard;

    float narrow = round_ / RING;                                            // the bays get narrower towards the top
    float bay = TAU * RING / BAYS * narrow;
    float cell = uv.x * BAYS, number = mod(floor(cell), BAYS);
    vec2 p = vec2((fract(cell) - 0.5) * bay, uv.y);
    float px = max(length(vec2(dFdx(p.y), dFdy(p.y))), 0.0008 * far) * 1.1;

    // ---- the lines: a great window in each bay, two smaller ones in it, a round one above them
    float great = lancet(p, bay, 9.0);
    float rib = line(bay * 0.5 - abs(p.x), 0.20, px);
    float gold = line(great, 0.15, px) * step(8.0, p.y) + rib;
    vec2 q = vec2(abs(p.x) - bay * 0.25, p.y);
    float small = lancet(q, bay * 0.43, 6.1);
    gold += 0.75 * line(small, 0.09, px) * step(0.35, p.y);
    vec2 eye = p - vec2(0.0, 11.05);
    float rose = length(eye), turn = atan(eye.y, eye.x) + Time * 0.05 * (mod(number, 2.0) * 2.0 - 1.0);
    gold += 0.85 * line(rose - 1.55, 0.12, px) + 0.7 * line(rose - 0.62, 0.08, px);
    float petal = abs(fract(turn / TAU * 8.0) - 0.5) * TAU / 8.0 * rose;     // eight spokes that turn slowly
    gold += 0.5 * line(petal, 0.06, px) * step(0.62, rose) * step(rose, 1.55);
    // over the windows a net that gets finer towards the top
    float top = p.y - 16.6;
    if (top > 0.0) {
        vec2 n = vec2(fract(uv.x * BAYS * 2.0), top / 2.6);
        float zig = abs(n.x - 0.5) * 2.0, slope = abs(fract(n.y * 0.5) * 2.0 - 1.0);
        gold += 0.6 * line((zig - slope) * bay * 0.35, 0.09, px);
    }
    gold += 0.8 * line(p.y - 16.5, 0.14, px) + 0.6 * line(p.y - 0.28, 0.16, px);

    float near_ = min(min(abs(bay * 0.5 - abs(p.x)) - 0.10, p.y > 8.0 ? abs(great) - 0.075 : 9.0), min(p.y > 0.35 ? abs(small) - 0.045 : 9.0, abs(rose - 1.55) - 0.06));
    float core = smoothstep(0.02, -0.09, near_), halo = exp(-max(near_, 0.0) * 4.5);

    // ---- the panes: every one has its own colour and breathes by itself
    vec2 slant = vec2(uv.x * BAYS * 7.0, p.y * 0.62);                        // little diamonds, as in old windows
    vec2 grid = vec2(slant.x + slant.y, slant.x - slant.y);
    vec2 id = floor(grid), in_ = fract(grid) - 0.5;
    id = mod(id, BAYS * 7.0);
    float own = hash(id), breath = 0.5 + 0.5 * sin(Time * (0.5 + own) + own * 40.0);
    float inGreat = smoothstep(0.05, -0.05, great);
    float side = 0.5 - max(abs(in_.x), abs(in_.y));
    float lead = 1.0 - smoothstep(0.02, 0.06 + px, side);
    // thick glass: brighter along the cut edge, and a gleam that slides over it
    float cut = smoothstep(0.17, 0.07, side) * (0.5 + 0.5 * dot(normalize(in_ + 0.0001), normalize(vec2(0.4, 1.0))));
    float gleam = smoothstep(0.10, 0.0, abs(fract(dot(in_, vec2(0.5, 0.35)) + own0(id) + Time * 0.07) - 0.5));
    float milk = 0.65 + 0.7 * ringNoise(vec2(uv.x * 1440.0, p.y * 3.1), 1440.0);
    vec3 glass = mix(vec3(1.0, 0.60, 0.20), vec3(1.0, 0.84, 0.52), own);
    if (own > 0.80) glass = vec3(1.0, 0.42, 0.30);
    if (own < 0.13) glass = vec3(0.30, 0.78, 0.74);
    if (rose < 1.55) glass = mix(vec3(1.0, 0.52, 0.16), vec3(1.0, 0.93, 0.70), smoothstep(1.3, 0.2, rose));
    float fine = 1.0 - smoothstep(0.10, 0.45, px);

    // ---- light that rises through it all
    float rise = ringNoise(vec2(uv.x * 72.0, p.y * 0.22 - Time * 0.33), 72.0) * 0.65 + ringNoise(vec2(uv.x * 168.0, p.y * 0.55 - Time * 0.72), 168.0) * 0.35;
    float stream = smoothstep(0.52, 0.86, rise);
    float foot = exp(-over * 0.75) * (0.55 + 0.75 * ringNoise(vec2(uv.x * 260.0, high * 0.8 - Time * 1.5), 260.0));

    // ---- somebody is near
    float close = exp(-far * far / 34.0);
    float rings = sin(far * 3.1 - Time * 4.2);
    rings = smoothstep(0.55, 1.0, rings) * exp(-far * 0.22);
    float thin = mix(0.34, 1.0, smoothstep(1.0, 7.0, far));                  // right before the eyes it must not blind

    // ---- the edge over the ground or over a gap, and the top where it melts into the sky
    float fade = 1.0 - smoothstep(13.0, 25.0, p.y) * 0.92;
    float burn = gap > 0.05 ? exp(-over * 2.1) * 1.5 + exp(-over * 9.0) * 1.2 : 0.0;
    vec3 n = normalize(vec3(out2.x, high * 0.8, out2.y));
    float graze = pow(1.0 - abs(dot(n, at / max(far, 0.001))), 2.0);

    float panes = (0.030 + 0.10 * breath * breath + 0.24 * stream) * (1.0 - 0.75 * lead * fine) * mix(0.45, 1.0, inGreat);
    panes *= mix(1.0, milk * (0.55 + 1.5 * cut + 1.1 * gleam), fine);
    panes *= 0.50 + 1.9 * close + 0.9 * rings + 0.7 * graze;
    float shineOn = 0.34 + 0.62 * stream + 1.0 * close + 1.1 * rings + 0.35 * graze;
    vec3 c = glass * panes * fade;
    c += mix(vec3(1.0, 0.56, 0.18), vec3(1.0, 0.88, 0.62), core) * gold * (0.55 + 0.6 * core) * shineOn * fade;
    c += vec3(1.0, 0.55, 0.18) * halo * shineOn * fade * 0.16;
    c += mix(vec3(1.0, 0.50, 0.14), vec3(1.0, 0.86, 0.55), foot) * foot * 0.46;
    c += mix(vec3(1.0, 0.52, 0.16), vec3(1.0, 0.95, 0.80), exp(-over * 5.0)) * burn;
    c += vec3(1.0, 0.66, 0.30) * graze * 0.05 * fade;

    // sparks that climb along the ribs
    float climb = fract(uv.y * 0.09 - Time * 0.16 + hash(vec2(floor(cell + 0.5), 3.0)));
    c += vec3(1.0, 0.90, 0.66) * smoothstep(0.96, 1.0, climb) * exp(-abs(bay * 0.5 - abs(p.x)) * 7.0) * 1.3 * fade;

    // the village is awake: a hot wave runs round and round
    float wave = pow(0.5 + 0.5 * cos((uv.x * 3.0 - Time * 0.45) * TAU), 6.0);
    c = mix(c, c * vec3(1.35, 0.50, 0.30) * (0.9 + 1.5 * wave) + vec3(0.16, 0.025, 0.0) * wave * fade, Alarm);

    // it gives way: everything flares up, and light runs down the glass into the ground
    float down = pow(0.5 + 0.5 * sin(high * 0.9 + Time * 7.0 + 3.0 * ringNoise(vec2(uv.x * 72.0, 0.5), 72.0)), 5.0);
    c += Fall * (c * (0.9 + 2.2 * down) + vec3(1.0, 0.62, 0.26) * down * 0.10 * fade + vec3(1.0, 0.70, 0.35) * exp(-over * 0.8) * 0.5);

    c *= thin * Strength;
    fragColor = vec4(c / (1.0 + 0.35 * max(c.r, max(c.g, c.b))), 1.0);
}
