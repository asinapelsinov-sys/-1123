#version 150

uniform sampler2D DiffuseSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 c = texture(DiffuseSampler, texCoord).rgb;
    float high = max(c.r, max(c.g, c.b));
    float low = min(c.r, min(c.g, c.b));
    float sat = high > 0.0 ? (high - low) / high : 0.0;
    // оттенок в градусах; 0 - чистый красный
    float hue = degrees(atan(1.7320508 * (c.g - c.b), 2.0 * c.r - c.g - c.b));
    float red = (1.0 - smoothstep(12.0, 20.0, hue)) * smoothstep(-28.0, -18.0, hue);
    red *= smoothstep(0.45, 0.62, sat) * smoothstep(0.03, 0.08, high);
    float grey = dot(c, vec3(0.299, 0.587, 0.114));
    fragColor = vec4(mix(vec3(grey), c, red), 1.0);
}
