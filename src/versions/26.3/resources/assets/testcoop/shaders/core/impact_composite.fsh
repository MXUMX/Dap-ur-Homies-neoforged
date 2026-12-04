#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;
layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;
layout(location = 0) out vec4 fragColor;

// The PIP texture is premultiplied. Vertex colour carries the impact background.
vec3 frameColor(vec2 uv) {
    vec4 entity = texture(Sampler0, clamp(uv, vec2(0.0), vec2(1.0)));
    return entity.rgb + vertexColor.rgb * (1.0 - entity.a);
}

void main() {
    vec2 d = texCoord0 - vec2(0.5);
    vec3 c = frameColor(texCoord0);
#ifdef COOP_CHROME
    float dist = length(d);
    vec2 off = (dist > 0.0001 ? d / dist : vec2(0.0)) * 0.022 * (0.3 + dist * 1.4);
    c = vec3(0.0);
    for (int i = 0; i < 8; i++) {
        vec2 uv = vec2(0.5) + d * (1.0 - 0.08 * float(i) / 7.0);
        c.r += 1.0 - frameColor(uv + off).r;
        c.g += 1.0 - frameColor(uv).g;
        c.b += 1.0 - frameColor(uv - off).b;
    }
    c /= 8.0;
#endif
#ifdef COOP_GRADE
    float gray = dot(c, vec3(0.299, 0.587, 0.114));
    float g = clamp((1.0 - gray - 0.5) * 2.2 + 0.5, 0.0, 1.0);
    g *= 1.0 - smoothstep(0.30, 0.80, length(d)) * 0.45;
    float redness = clamp((c.r - max(c.g, c.b)) * 2.5, 0.0, 1.0);
    c = mix(vec3(g), vec3(0.92, 0.02, 0.06), redness);
#endif
#ifdef COOP_CHROMA
    vec2 offset = d * 0.10;
    c = vec3(frameColor(texCoord0 + offset).r, c.g, frameColor(texCoord0 - offset).b);
#endif
#ifdef COOP_RADIAL
    c = vec3(0.0);
    float total = 0.0;
    for (int i = 0; i < 8; i++) {
        float weight = (8.0 - float(i)) / 8.0;
        c += frameColor(texCoord0 - d * (0.035 / 8.0) * float(i)) * weight;
        total += weight;
    }
    c /= total;
#endif
    fragColor = vec4(c, 1.0);
}
