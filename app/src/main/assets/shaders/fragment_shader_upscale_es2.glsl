#version 100
// Upscaling clássico (sem IA) para os modos BILINEAR / NEAREST / BICUBIC /
// LANCZOS / MITCHELL / LANCZOS3 / SPLINE16 / SPLINE36 / CAS.
// O frame é renderizado numa textura maior (output = input * fator) e cada
// fragmento reamostra a entrada com o kernel selecionado via uMode.
//
// Comparação A/B: com uSplitCompare > 0.5, a metade direita da tela exibe a
// amostragem bilinear pura (como o player faria sem efeito) e a esquerda usa o
// algoritmo ativo, separadas por uma linha escura.

precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uInputSize;
uniform float uScale;       // inputWidth / outputWidth (ex.: 0.5 para 2x)
uniform float uCasStrength; // 0 = sem nitidez; 1 = CAS ativo
uniform float uSplitCompare;// 1 = modo comparação dividido ao meio
uniform float uMode;        // 0 bilinear, 1 nearest, 2 bicubic, 3 lanczos,
                            // 4 mitchell, 5 lanczos3, 6 spline16, 7 spline36

varying vec2 vTexSamplingCoord;

vec3 SampleBilinear(vec2 uv) { return texture2D(uTexSampler, uv).rgb; }

// Catmull-Rom (bicúbico) — peso cúbico com 4 taps por eixo.
float cub(float t) {
  if (t < 0.0) t = -t;
  if (t < 1.0) return 1.5 * t * t * t - 2.5 * t * t + 1.0;
  if (t < 2.0) return -0.5 * t * t * t + 2.5 * t * t - 4.0 * t + 2.0;
  return 0.0;
}

vec3 SampleBicubic(vec2 uv) {
  vec2 texel = 1.0 / uInputSize;
  vec2 center = uv * uInputSize - vec2(0.5);
  vec2 f = fract(center);
  vec2 i = center - f;
  vec3 acc = vec3(0.0);
  float sumW = 0.0;
  for (int y = -1; y <= 2; y++) {
    for (int x = -1; x <= 2; x++) {
      float wx = cub(float(x) - f.x);
      float wy = cub(float(y) - f.y);
      float w = wx * wy;
      if (w == 0.0) continue;
      vec3 c = texture2D(uTexSampler, (i + vec2(float(x), float(y))) * texel).rgb;
      acc += c * w;
      sumW += w;
    }
  }
  return acc / max(sumW, 1e-5);
}

// Lanczos-2 — janela sinc com raio 2 (4x4 taps).
float sinc(float x) {
  if (x == 0.0) return 1.0;
  float px = 3.14159265359 * x;
  return sin(px) / px;
}

float lanczosW(float t) {
  t = abs(t);
  if (t >= 2.0) return 0.0;
  return sinc(t) * sinc(t / 2.0);
}

vec3 SampleLanczos(vec2 uv) {
  vec2 texel = 1.0 / uInputSize;
  vec2 center = uv * uInputSize - vec2(0.5);
  vec2 f = fract(center);
  vec2 i = center - f;
  vec3 acc = vec3(0.0);
  float sumW = 0.0;
  for (int y = -1; y <= 2; y++) {
    for (int x = -1; x <= 2; x++) {
      float wx = lanczosW(float(x) - f.x);
      float wy = lanczosW(float(y) - f.y);
      float w = wx * wy;
      if (w == 0.0) continue;
      vec3 c = texture2D(uTexSampler, (i + vec2(float(x), float(y))) * texel).rgb;
      acc += c * w;
      sumW += w;
    }
  }
  return acc / max(sumW, 1e-5);
}

// Mitchell-Netravalli (B=C=1/3) — bicúbico suave, praticamente sem halos
// nem ringing (mesma base do filtro "mitchell" do mpv).
float mitchellW(float t) {
  if (t < 0.0) t = -t;
  if (t < 1.0) return (7.0 * t * t * t - 12.0 * t * t + 16.0 / 3.0) / 6.0;
  if (t < 2.0) return (-7.0 * t * t * t + 36.0 * t * t - 60.0 * t + 32.0) / 18.0;
  return 0.0;
}

vec3 SampleMitchell(vec2 uv) {
  vec2 texel = 1.0 / uInputSize;
  vec2 center = uv * uInputSize - vec2(0.5);
  vec2 f = fract(center);
  vec2 i = center - f;
  vec3 acc = vec3(0.0);
  float sumW = 0.0;
  for (int y = -1; y <= 2; y++) {
    for (int x = -1; x <= 2; x++) {
      float wx = mitchellW(float(x) - f.x);
      float wy = mitchellW(float(y) - f.y);
      float w = wx * wy;
      if (w == 0.0) continue;
      vec3 c = texture2D(uTexSampler, (i + vec2(float(x), float(y))) * texel).rgb;
      acc += c * w;
      sumW += w;
    }
  }
  return acc / max(sumW, 1e-5);
}

// Lanczos-3 — sinc janelado por sinc com raio 3 (6x6 taps), mais nítido
// que o Lanczos-2 para escalas maiores.
float lanczos3W(float t) {
  t = abs(t);
  if (t >= 3.0) return 0.0;
  return sinc(t) * sinc(t / 3.0);
}

vec3 SampleLanczos3(vec2 uv) {
  vec2 texel = 1.0 / uInputSize;
  vec2 center = uv * uInputSize - vec2(0.5);
  vec2 f = fract(center);
  vec2 i = center - f;
  vec3 acc = vec3(0.0);
  float sumW = 0.0;
  for (int y = -2; y <= 3; y++) {
    for (int x = -2; x <= 3; x++) {
      float wx = lanczos3W(float(x) - f.x);
      float wy = lanczos3W(float(y) - f.y);
      float w = wx * wy;
      if (w == 0.0) continue;
      vec3 c = texture2D(uTexSampler, (i + vec2(float(x), float(y))) * texel).rgb;
      acc += c * w;
      sumW += w;
    }
  }
  return acc / max(sumW, 1e-5);
}

// Spline16 (mpv) — spline bicúbico de 4 taps; nítido com menos ringing
// que o Catmull-Rom.
float spline16W(float t) {
  if (t < 0.0) t = -t;
  if (t < 1.0) return ((t - 9.0 / 5.0) * t - 1.0 / 5.0) * t + 1.0;
  return ((-1.0 / 3.0 * (t - 1.0) + 4.0 / 5.0) * (t - 1.0) - 7.0 / 15.0) * (t - 1.0);
}

vec3 SampleSpline16(vec2 uv) {
  vec2 texel = 1.0 / uInputSize;
  vec2 center = uv * uInputSize - vec2(0.5);
  vec2 f = fract(center);
  vec2 i = center - f;
  vec3 acc = vec3(0.0);
  float sumW = 0.0;
  for (int y = -1; y <= 2; y++) {
    for (int x = -1; x <= 2; x++) {
      float wx = spline16W(float(x) - f.x);
      float wy = spline16W(float(y) - f.y);
      float w = wx * wy;
      if (w == 0.0) continue;
      vec3 c = texture2D(uTexSampler, (i + vec2(float(x), float(y))) * texel).rgb;
      acc += c * w;
      sumW += w;
    }
  }
  return acc / max(sumW, 1e-5);
}

// Spline36 (mpv) — spline de 6 taps; qualidade próxima do Lanczos.
float spline36W(float t) {
  if (t < 0.0) t = -t;
  if (t < 1.0) return ((13.0 / 11.0 * t - 453.0 / 209.0) * t - 3.0 / 209.0) * t + 1.0;
  if (t < 2.0) return ((-6.0 / 11.0 * (t - 1.0) + 270.0 / 209.0) * (t - 1.0) - 156.0 / 209.0) * (t - 1.0);
  return ((1.0 / 11.0 * (t - 2.0) - 45.0 / 209.0) * (t - 2.0) + 26.0 / 209.0) * (t - 2.0);
}

vec3 SampleSpline36(vec2 uv) {
  vec2 texel = 1.0 / uInputSize;
  vec2 center = uv * uInputSize - vec2(0.5);
  vec2 f = fract(center);
  vec2 i = center - f;
  vec3 acc = vec3(0.0);
  float sumW = 0.0;
  for (int y = -2; y <= 3; y++) {
    for (int x = -2; x <= 3; x++) {
      float wx = spline36W(float(x) - f.x);
      float wy = spline36W(float(y) - f.y);
      float w = wx * wy;
      if (w == 0.0) continue;
      vec3 c = texture2D(uTexSampler, (i + vec2(float(x), float(y))) * texel).rgb;
      acc += c * w;
      sumW += w;
    }
  }
  return acc / max(sumW, 1e-5);
}

// Nitidez adaptativa de contraste (estilo AMD CAS): unsharp mask 5 pontos
// com clamp no min/max da vizinhança (evita halos). uCasStrength controla.
vec3 ApplyCas(vec2 uv, vec3 color) {
  float strength = uCasStrength;
  if (strength <= 0.001) return color;
  vec2 d = 1.0 / uInputSize;
  vec3 t = texture2D(uTexSampler, uv + vec2(0.0, -d.y)).rgb;
  vec3 b = texture2D(uTexSampler, uv + vec2(0.0,  d.y)).rgb;
  vec3 l = texture2D(uTexSampler, uv + vec2(-d.x, 0.0)).rgb;
  vec3 r = texture2D(uTexSampler, uv + vec2( d.x, 0.0)).rgb;
  vec3 tl = texture2D(uTexSampler, uv + vec2(-d.x, -d.y)).rgb;
  vec3 tr = texture2D(uTexSampler, uv + vec2( d.x, -d.y)).rgb;
  vec3 bl = texture2D(uTexSampler, uv + vec2(-d.x,  d.y)).rgb;
  vec3 br = texture2D(uTexSampler, uv + vec2( d.x,  d.y)).rgb;
  vec3 mn = min(min(min(t, b), min(l, r)), min(min(tl, tr), min(bl, br)));
  vec3 mx = max(max(max(t, b), max(l, r)), max(max(tl, tr), max(bl, br)));
  vec3 sharp = color + (color * 5.0 - t - b - l - r) * strength;
  return clamp(sharp, mn, mx);
}

void main() {
  if (uSplitCompare > 0.5) {
    if (vTexSamplingCoord.x > 0.5 + 0.001) {
      gl_FragColor = vec4(SampleBilinear(vTexSamplingCoord), 1.0);
      return;
    }
    if (vTexSamplingCoord.x > 0.5 - 0.001) {
      gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
      return;
    }
  }

  vec3 color;
  if (uMode < 0.5) {
    color = SampleBilinear(vTexSamplingCoord);
  } else if (uMode < 1.5) {
    // Nearest: cada pixel de saída pega o texel de entrada mais próximo.
    // uScale = inputWidth / outputWidth (< 1 quando ampliando), então a
    // coordenada do texel é floor(uv * inputSize).
    vec2 p = floor(vTexSamplingCoord * uInputSize);
    color = texture2D(uTexSampler, (p + 0.5) / uInputSize).rgb;
  } else if (uMode < 2.5) {
    color = SampleBicubic(vTexSamplingCoord);
  } else if (uMode < 3.5) {
    color = SampleLanczos(vTexSamplingCoord);
  } else if (uMode < 4.5) {
    color = SampleMitchell(vTexSamplingCoord);
  } else if (uMode < 5.5) {
    color = SampleLanczos3(vTexSamplingCoord);
  } else if (uMode < 6.5) {
    color = SampleSpline16(vTexSamplingCoord);
  } else {
    color = SampleSpline36(vTexSamplingCoord);
  }

  color = ApplyCas(vTexSamplingCoord, color);
  gl_FragColor = vec4(color, 1.0);
}
