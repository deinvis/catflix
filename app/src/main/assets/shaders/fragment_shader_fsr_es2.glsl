#version 100
// FSR 1.0 (AMD) — EASU upscaling + RCAS sharpening in a single pass.
// GLSL ES 2.0 port of "An optimized AMD FSR 1.0 implementation for Mobiles"
// (EASU + RCAS combined) by atyuwen, MIT license:
//   https://gist.github.com/atyuwen/78d6e810e6d0f7fd4aa6207d416f2eeb
// 12 explicit taps (mpv PlayKit port fallback path) reused for both EASU and RCAS.

precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uInputSize;
uniform float uEasuCon0X;
uniform float uSplitCompare; // 1 = comparação A/B (direita = bilinear puro)

varying vec2 vTexSamplingCoord;

const float FSR_RCAS_LIMIT = 0.25;

float APrxLoRcpF1(float a) { return 1.0 / max(a, 1e-5); }
float APrxLoRsqF1(float a) { return inversesqrt(max(a, 1e-5)); }
float ASatF1(float x) { return clamp(x, 0.0, 1.0); }
float AMin3F1(float x, float y, float z) { return min(x, min(y, z)); }
float AMax3F1(float x, float y, float z) { return max(x, max(y, z)); }

vec3 FsrEasuSample(vec2 p) {
  return texture2D(uTexSampler, p).rgb;
}

void FsrEasuTapF(
  inout vec3 aC,
  inout float aW,
  vec2 off,
  vec2 dir,
  vec2 len,
  float lob,
  float clp,
  vec3 c) {
  vec2 v;
  v.x = (off.x * dir.x) + (off.y * dir.y);
  v.y = (off.x * (-dir.y)) + (off.y * dir.x);
  v *= len;
  float d2 = v.x * v.x + v.y * v.y;
  d2 = min(d2, clp);
  float wB = (2.0 / 5.0) * d2 - 1.0;
  float wA = lob * d2 - 1.0;
  wB *= wB;
  wA *= wA;
  wB = (25.0 / 16.0) * wB - (25.0 / 16.0 - 1.0);
  float w = wB * wA;
  aC += c * w;
  aW += w;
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
  vec2 invInputSize = 1.0 / uInputSize;
  vec2 pp = vTexSamplingCoord * uInputSize - vec2(0.5);
  vec2 fp = floor(pp);
  vec2 frac = pp - fp;

  // RCAS cross + EASU direction samples (5 bilinear samples).
  vec3 sC = FsrEasuSample(vTexSamplingCoord);
  vec3 sA = FsrEasuSample(vTexSamplingCoord - vec2(0.0, invInputSize.y));
  vec3 sB = FsrEasuSample(vTexSamplingCoord - vec2(invInputSize.x, 0.0));
  vec3 sD = FsrEasuSample(vTexSamplingCoord + vec2(invInputSize.x, 0.0));
  vec3 sE = FsrEasuSample(vTexSamplingCoord + vec2(0.0, invInputSize.y));

  // Combined RCAS: min/max of ring for peak range.
  float mn4R = min(AMin3F1(sA.r, sB.r, sD.r), sE.r);
  float mn4G = min(AMin3F1(sA.g, sB.g, sD.g), sE.g);
  float mn4B = min(AMin3F1(sA.b, sB.b, sD.b), sE.b);
  float mx4R = max(AMax3F1(sA.r, sB.r, sD.r), sE.r);
  float mx4G = max(AMax3F1(sA.g, sB.g, sD.g), sE.g);
  float mx4B = max(AMax3F1(sA.b, sB.b, sD.b), sE.b);

  vec2 peakC = vec2(1.0, -4.0);
  float hitMinR = mn4R * APrxLoRcpF1(4.0 * mx4R);
  float hitMinG = mn4G * APrxLoRcpF1(4.0 * mx4G);
  float hitMinB = mn4B * APrxLoRcpF1(4.0 * mx4B);
  float hitMaxR = (peakC.x - mx4R) * APrxLoRcpF1(4.0 * mn4R + peakC.y);
  float hitMaxG = (peakC.x - mx4G) * APrxLoRcpF1(4.0 * mn4G + peakC.y);
  float hitMaxB = (peakC.x - mx4B) * APrxLoRcpF1(4.0 * mn4B + peakC.y);
  float lobeR = max(-hitMinR, hitMaxR);
  float lobeG = max(-hitMinG, hitMaxG);
  float lobeB = max(-hitMinB, hitMaxB);
  float lobe = max(-FSR_RCAS_LIMIT, min(AMax3F1(lobeR, lobeG, lobeB), 0.0)) * uEasuCon0X;
  float rcpL = APrxLoRcpF1(4.0 * lobe + 1.0);
  vec3 contrast = (lobe * sA + lobe * sB + lobe * sD + lobe * sE) * rcpL;

  // EASU direction from cross luma.
  float lA = sA.r * 0.5 + sA.g;
  float lB = sB.r * 0.5 + sB.g;
  float lC = sC.r * 0.5 + sC.g;
  float lD = sD.r * 0.5 + sD.g;
  float lE = sE.r * 0.5 + sE.g;
  float dc = lD - lC;
  float cb = lC - lB;
  float lenX = max(abs(dc), abs(cb));
  lenX = APrxLoRcpF1(lenX);
  float dirX = lD - lB;
  lenX = ASatF1(abs(dirX) * lenX);
  lenX *= lenX;
  float ec = lE - lC;
  float ca = lC - lA;
  float lenY = max(abs(ec), abs(ca));
  lenY = APrxLoRcpF1(lenY);
  float dirY = lE - lA;
  lenY = ASatF1(abs(dirY) * lenY);
  float len = lenY * lenY + lenX;
  vec2 dir = vec2(dirX, dirY);

  vec2 dir2 = dir * dir;
  float dirR = dir2.x + dir2.y;
  if (dirR < 1.0 / 64.0) {
    gl_FragColor = vec4(contrast + sC * rcpL, 1.0);
    return;
  }
  dirR = APrxLoRsqF1(dirR);
  dir *= dirR;
  len = len * 0.5;
  len *= len;
  float stretch = (dir.x * dir.x + dir.y * dir.y) * APrxLoRcpF1(max(abs(dir.x), abs(dir.y)));
  vec2 len2 = vec2(1.0 + (stretch - 1.0) * len, 1.0 + (-0.5) * len);
  float lob = 0.5 + ((1.0 / 4.0 - 0.04) - 0.5) * len;
  float clp = APrxLoRcpF1(lob);

  // 12-tap kernel.
  //    b c
  //  e f g h
  //  i j k l
  //    n o
  vec3 b = FsrEasuSample((fp + vec2(0.5, -0.5)) * invInputSize);
  vec3 c = FsrEasuSample((fp + vec2(1.5, -0.5)) * invInputSize);
  vec3 e = FsrEasuSample((fp + vec2(-0.5, 0.5)) * invInputSize);
  vec3 f = FsrEasuSample((fp + vec2(0.5, 0.5)) * invInputSize);
  vec3 g = FsrEasuSample((fp + vec2(1.5, 0.5)) * invInputSize);
  vec3 h = FsrEasuSample((fp + vec2(2.5, 0.5)) * invInputSize);
  vec3 i = FsrEasuSample((fp + vec2(-0.5, 1.5)) * invInputSize);
  vec3 j = FsrEasuSample((fp + vec2(0.5, 1.5)) * invInputSize);
  vec3 k = FsrEasuSample((fp + vec2(1.5, 1.5)) * invInputSize);
  vec3 l = FsrEasuSample((fp + vec2(2.5, 1.5)) * invInputSize);
  vec3 n = FsrEasuSample((fp + vec2(0.5, 2.5)) * invInputSize);
  vec3 o = FsrEasuSample((fp + vec2(1.5, 2.5)) * invInputSize);

  vec3 aC = vec3(0.0);
  float aW = 0.0;
  FsrEasuTapF(aC, aW, vec2(0.0, -1.0) - frac, dir, len2, lob, clp, b);
  FsrEasuTapF(aC, aW, vec2(1.0, -1.0) - frac, dir, len2, lob, clp, c);
  FsrEasuTapF(aC, aW, vec2(-1.0, 1.0) - frac, dir, len2, lob, clp, i);
  FsrEasuTapF(aC, aW, vec2(0.0, 1.0) - frac, dir, len2, lob, clp, j);
  FsrEasuTapF(aC, aW, vec2(0.0, 0.0) - frac, dir, len2, lob, clp, f);
  FsrEasuTapF(aC, aW, vec2(-1.0, 0.0) - frac, dir, len2, lob, clp, e);
  FsrEasuTapF(aC, aW, vec2(1.0, 1.0) - frac, dir, len2, lob, clp, k);
  FsrEasuTapF(aC, aW, vec2(2.0, 1.0) - frac, dir, len2, lob, clp, l);
  FsrEasuTapF(aC, aW, vec2(2.0, 0.0) - frac, dir, len2, lob, clp, h);
  FsrEasuTapF(aC, aW, vec2(1.0, 0.0) - frac, dir, len2, lob, clp, g);
  FsrEasuTapF(aC, aW, vec2(1.0, 2.0) - frac, dir, len2, lob, clp, o);
  FsrEasuTapF(aC, aW, vec2(0.0, 2.0) - frac, dir, len2, lob, clp, n);

  vec3 pix = contrast + aC * vec3(APrxLoRcpF1(aW) * rcpL);
  gl_FragColor = vec4(pix, 1.0);
}
