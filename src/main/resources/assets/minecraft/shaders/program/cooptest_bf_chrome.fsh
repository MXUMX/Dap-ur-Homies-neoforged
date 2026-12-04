#version 150

// BLACK FLASH chrome impact frame — 1.21.1 port of
// cooptest:shaders/post/blackflash/chrome_frame.fsh.
// Inverts the white impact frame (black bg, white entities), then splits the
// colour channels with a light zoom blur toward the centre.

uniform sampler2D DiffuseSampler;
uniform float Split;
uniform float Blur;
uniform float Invert;

in vec2 texCoord;

out vec4 fragColor;

const int SAMPLES = 8;

vec3 frameColor(vec2 uv) {
    vec3 c = texture(DiffuseSampler, uv).rgb;
    return mix(c, 1.0 - c, Invert);
}

void main() {
    vec2 center = vec2(0.5);
    vec2 d      = texCoord - center;
    float dist  = length(d);
    vec2 dir    = dist > 0.0001 ? d / dist : vec2(0.0);
    vec2 off    = dir * Split * (0.3 + dist * 1.4);

    vec3 acc = vec3(0.0);
    for (int i = 0; i < SAMPLES; i++) {
        float t  = float(i) / float(SAMPLES - 1);
        vec2 uv  = center + d * (1.0 - Blur * t);
        acc.r += frameColor(uv + off).r;
        acc.g += frameColor(uv).g;
        acc.b += frameColor(uv - off).b;
    }
    fragColor = vec4(acc / float(SAMPLES), 1.0);
}
