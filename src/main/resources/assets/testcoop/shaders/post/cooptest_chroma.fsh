#version 330

uniform sampler2D InSampler;

layout(std140) uniform EffectConfig {
    float ChromaOffset;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 dir  = texCoord - vec2(0.5);
    float dist = length(dir);
    // Edge-based split: stronger at corners, zero at center
    vec2 offset = (dist > 0.001)
        ? normalize(dir) * ChromaOffset * dist * 2.0
        : vec2(0.0);

    float r = texture(InSampler, texCoord + offset).r;
    float g = texture(InSampler, texCoord).g;
    float b = texture(InSampler, texCoord - offset).b;

    fragColor = vec4(r, g, b, 1.0);
}
