#version 100
// Super Resolução estilo SaimoTV — CAS (Contrast Adaptive Sharpening)
// sobre a luminância Rec.709, com:
//   - Noise gate (smoothstep): não realça blocos de compressão / granulação.
//   - Trava anti-halo: clamp ao mínimo/máximo local da vizinhança 3x3.
// Inspiração: app SaimoTV-Android (Upscaling.kt / CasShaderProgram).
// uSharpness = intensidade; uUltraMode > 0.5 = modo 4K (força maior).

precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uTexelSize;      // (1/w, 1/h) da textura de entrada
uniform float uSharpness;     // 0..1
uniform float uUltraMode;     // 0 = HD, 1 = 4K
uniform float uSplitCompare;  // 1 = comparação A/B (direita = amostra pura)

varying vec2 vTexSamplingCoord;

float luma(vec3 rgb) {
  return dot(rgb, vec3(0.2126, 0.7152, 0.0722));
}

void main() {
  if (uSplitCompare > 0.5) {
    if (vTexSamplingCoord.x > 0.5 + 0.001) {
      gl_FragColor = vec4(texture2D(uTexSampler, vTexSamplingCoord).rgb, 1.0);
      return;
    }
    if (vTexSamplingCoord.x > 0.5 - 0.001) {
      gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
      return;
    }
  }

  vec2 uv = vTexSamplingCoord;
  vec2 px = uTexelSize;

  vec4 center = texture2D(uTexSampler, uv);
  vec3 c = center.rgb;
  vec3 n = texture2D(uTexSampler, uv + vec2(0.0, -px.y)).rgb;
  vec3 s = texture2D(uTexSampler, uv + vec2(0.0, px.y)).rgb;
  vec3 w = texture2D(uTexSampler, uv + vec2(-px.x, 0.0)).rgb;
  vec3 e = texture2D(uTexSampler, uv + vec2(px.x, 0.0)).rgb;
  vec3 nw = texture2D(uTexSampler, uv + vec2(-px.x, -px.y)).rgb;
  vec3 ne = texture2D(uTexSampler, uv + vec2(px.x, -px.y)).rgb;
  vec3 sw = texture2D(uTexSampler, uv + vec2(-px.x, px.y)).rgb;
  vec3 se = texture2D(uTexSampler, uv + vec2(px.x, px.y)).rgb;

  float lc = luma(c);
  float ln = luma(n);
  float ls = luma(s);
  float lw = luma(w);
  float le = luma(e);
  float lnw = luma(nw);
  float lne = luma(ne);
  float lsw = luma(sw);
  float lse = luma(se);

  float mn4 = min(min(ln, ls), min(lw, le));
  float mx4 = max(max(ln, ls), max(lw, le));
  float mnDiag = min(min(lnw, lne), min(lsw, lse));
  float mxDiag = max(max(lnw, lne), max(lsw, lse));

  float mnL = 0.5 * (mn4 + min(mn4, min(mnDiag, lc)));
  float mxL = 0.5 * (mx4 + max(mx4, max(mxDiag, lc)));

  // Noise gate: ignora áreas lisas para não amplificar blocos de compressão.
  float contrast = mxL - mnL;
  float noiseGate = smoothstep(0.015, 0.055, contrast);

  float amp = clamp(min(mnL, 1.0 - mxL) / max(mxL, 0.0001), 0.0, 1.0);
  amp = sqrt(amp);

  float strength = (uUltraMode > 0.5) ? 0.82 : 0.55;
  float peak = -1.0 / mix(8.0, 5.0, strength * clamp(uSharpness, 0.0, 1.0));
  float wt = amp * peak * noiseGate;
  float diagWt = (uUltraMode > 0.5) ? (wt * 0.25) : 0.0;

  float sumW = 1.0 + 4.0 * wt + 4.0 * diagWt;
  float sharpL = (lc + (ln + ls + lw + le) * wt + (lnw + lne + lsw + lse) * diagWt) / max(sumW, 0.0001);

  // Trava anti-halo estrita: nunca ultrapassa o mínimo/máximo local.
  sharpL = clamp(sharpL, mnL, mxL);

  float delta = sharpL - lc;
  vec3 outColor = clamp(c + vec3(delta), 0.0, 1.0);
  gl_FragColor = vec4(outColor, center.a);
}
