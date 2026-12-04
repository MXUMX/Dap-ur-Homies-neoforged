#version 150

// BLACK FLASH screen grade — 1.21.1 port of cooptest:shaders/post/blackflash/black_flash.fsh.
// Crushed (inverted) black & white, strong reds survive, darker edges.
// Values live in program/cooptest_bf_grade.json.

uniform sampler2D DiffuseSampler;
uniform float Invert;
uniform float Contrast;
uniform float RedKeep;
uniform float EdgeDark;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 c = texture(DiffuseSampler, texCoord).rgb;

    float gray = dot(c, vec3(0.299, 0.587, 0.114));
    float g = mix(gray, 1.0 - gray, Invert);
    g = clamp((g - 0.5) * Contrast + 0.5, 0.0, 1.0);

    float edge = smoothstep(0.30, 0.80, length(texCoord - vec2(0.5)));
    g *= 1.0 - edge * EdgeDark;

    float redness = clamp((c.r - max(c.g, c.b)) * 2.5, 0.0, 1.0);
    vec3 red = vec3(0.92, 0.02, 0.06);

    fragColor = vec4(mix(vec3(g), red, redness * RedKeep), 1.0);
}
