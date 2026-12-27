#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float Time;
uniform float Progress;
uniform float Glitch;

in vec2 texCoord;

out vec4 fragColor;

float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }

/** Насколько пиксель красный: узкий диапазон оттенка, чтобы дерево и песок остались серыми. */
float redness(vec3 c) {
    float high = max(c.r, max(c.g, c.b));
    float low = min(c.r, min(c.g, c.b));
    float sat = high > 0.0 ? (high - low) / high : 0.0;
    float hue = degrees(atan(1.7320508 * (c.g - c.b), 2.0 * c.r - c.g - c.b));
    float red = (1.0 - smoothstep(10.0, 17.0, hue)) * smoothstep(-34.0, -24.0, hue);
    return red * smoothstep(0.42, 0.56, sat) * smoothstep(0.025, 0.07, high);
}

void main() {
    vec2 px = 1.0 / InSize;
    vec2 p = (texCoord - 0.5) * vec2(InSize.x / InSize.y, 1.0);
    float d = length(p);
    float reach = length(vec2(InSize.x / InSize.y, 1.0)) * 0.5 + 0.08;
    float radius = Progress * reach;
    float inside = Progress >= 0.999 ? 1.0 : step(0.001, Progress) * (1.0 - smoothstep(radius - 0.05, radius, d));
    float moving = step(0.001, Progress) * step(Progress, 0.999);
    float ring = moving * exp(-pow((d - radius) * 22.0, 2.0));

    // дрожь и рваные строки в момент перехода, волна искажает картинку на своём гребне
    vec2 uv = texCoord;
    float line = floor(texCoord.y * 38.0);
    uv.x += (hash(vec2(line, floor(Time * 400.0))) - 0.5) * 0.05 * Glitch * step(0.72, hash(vec2(floor(Time * 300.0), line)));
    uv += Glitch * 0.004 * vec2(sin(Time * 900.0), cos(Time * 700.0));
    vec2 dir = d > 0.0 ? p / d : vec2(0.0);
    uv -= dir * ring * 0.035;

    float split = (Glitch * 6.0 + ring * 10.0) * px.x;
    vec3 c = vec3(texture(DiffuseSampler, uv + vec2(split, 0.0)).r,
                  texture(DiffuseSampler, uv).g,
                  texture(DiffuseSampler, uv - vec2(split, 0.0)).b);

    // нуар: жёсткий контраст, чернильные контуры, зерно, тёмные края
    float l = luma(c);
    float left = luma(texture(DiffuseSampler, uv - vec2(px.x, 0.0)).rgb);
    float right = luma(texture(DiffuseSampler, uv + vec2(px.x, 0.0)).rgb);
    float up = luma(texture(DiffuseSampler, uv + vec2(0.0, px.y)).rgb);
    float down = luma(texture(DiffuseSampler, uv - vec2(0.0, px.y)).rgb);
    float edge = smoothstep(0.08, 0.30, abs(left - right) + abs(up - down));
    float grey = smoothstep(0.0, 0.72, l);
    grey = mix(grey, grey * grey * (3.0 - 2.0 * grey), 0.7);
    grey *= 1.0 - 0.65 * edge;
    grey += (hash(texCoord * InSize + fract(Time * 97.0) * 100.0) - 0.5) * 0.09;
    grey = clamp(grey, 0.0, 1.0);

    vec3 blood = mix(vec3(0.34, 0.0, 0.0), vec3(1.0, 0.02, 0.03), smoothstep(0.02, 0.55, l));
    blood *= 1.0 - 0.35 * edge;
    vec3 noir = mix(vec3(grey), blood, redness(c));
    noir *= 1.0 - 0.55 * smoothstep(0.45, 1.05, d);

    vec3 result = mix(c, noir, inside);
    result = mix(result, vec3(0.95, 0.0, 0.03), ring * 0.85);
    result += vec3(0.35, -0.02, -0.02) * Glitch * smoothstep(0.25, 0.9, d);
    fragColor = vec4(clamp(result, 0.0, 1.0), 1.0);
}
