#version 150
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
out vec4 fragColor;
void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    if (color.a < 0.01) discard;
    // Keep ordinary distant fog; only self-emission has a longer minimum range.
    // The environment and the animal's unlit skin retain their original fog.
    float end = max(FogEnd, 32.0);
    float start = min(max(FogStart, 12.0), end - 0.001);
    float visibility = 1.0 - smoothstep(start, end, vertexDistance);
    // One fade, via alpha: do not multiply both RGB and alpha by fog as before.
    fragColor = vec4(min(vec3(1.0), color.rgb * 2.5), color.a * visibility);
}
