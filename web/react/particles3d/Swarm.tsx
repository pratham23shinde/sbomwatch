import { useEffect, useRef, useState } from 'react';
import ParticleCloud from './ParticleCloud';
import { random } from './random';

/**
 * A flock of solid, softly lit beads that flies a loop across the whole hero. Beads stream
 * through the body: they appear at the back, travel forward and dissolve at the front, so the
 * flock renews itself as it flies. Every few seconds the flock flies to an open spot and gathers
 * into a shape (DNA, a ring, a ringed planet, a Mobius band or a ripple), holds it, then flows back
 * into flight. Gathering and release are slow and eased, and each bead arcs into place.
 * Beads are opaque and hide one another by depth. Where the flock passes behind the headline it
 * fades toward the ground, so the text stays readable. The pointer draws beads in and swirls
 * them. The flight path and the stream complete whole cycles in `loopSeconds`.
 *
 * Without WebGL it falls back to the canvas version, so the hero never goes empty.
 */
export interface SwarmProps {
  count?: number;
  loopSeconds?: number;
  /** Seconds of free flight between shapes, how long a shape holds, and how long it takes to gather and to release. */
  shapeEvery?: number;
  shapeHold?: number;
  gatherSeconds?: number;
  releaseSeconds?: number;
  /** The ground colour behind the beads, used for depth fog. */
  ground?: string;
  /** Share of the width, from the left, where the headline sits and the flock fades. */
  textZone?: number;
}

const SHAPES = 6; // DNA, ring, planet, Mobius band, ripple, spine
/** Share of the flock that builds each shape, and the bead size it uses. Fine shapes use fewer, smaller beads. */
const SHAPE_SHARE = [0.22, 0.42, 0.4, 0.34, 0.4, 0.42];
const SHAPE_BEAD = [0.55, 0.8, 0.75, 0.68, 0.68, 0.62];

const VERTEX = `
precision highp float;
attribute vec4 aBody;  // x place in the stream, y spread, z angle, w churn turns per loop
attribute vec4 aMeta;  // x size in px, y shade, z stray, w seed
attribute vec4 aShape; // four random numbers that place the bead within a shape

uniform float uPhase;
uniform float uBodyLength;
uniform float uFlowTurns;
uniform float uPitch;
uniform vec2 uResolution;
uniform vec2 uCentre;
uniform vec2 uScale;
uniform vec2 uPointer;
uniform float uActive;
uniform float uDpr;
uniform float uShape;
uniform float uShapeWeight;
uniform float uShapeSpin;
uniform float uTextZone;
uniform vec2 uShapeAnchor;
uniform float uShapeShare;
uniform float uShapeBead;

varying float vShade;
varying float vFog;

const float TAU = 6.28318530718;
const float PI = 3.14159265359;

// The loop the flock flies. Whole-number frequencies, so it closes on itself.
vec3 path(float u) {
  float a = TAU * u;
  return vec3(
    0.95 * cos(a) + 0.22 * cos(2.0 * a + 0.7),
    0.30 * sin(2.0 * a) + 0.16 * sin(3.0 * a + 1.0),
    0.85 * sin(a) + 0.18 * sin(3.0 * a)
  );
}

vec3 rotX(vec3 p, float a) {
  float c = cos(a);
  float s = sin(a);
  return vec3(p.x, p.y * c - p.z * s, p.y * s + p.z * c);
}

vec3 rotY(vec3 p, float a) {
  float c = cos(a);
  float s = sin(a);
  return vec3(p.x * c + p.z * s, p.y, -p.x * s + p.z * c);
}

vec3 rotZ(vec3 p, float a) {
  float c = cos(a);
  float s = sin(a);
  return vec3(p.x * c - p.y * s, p.x * s + p.y * c, p.z);
}

// Where a bead sits in each shape, at about unit radius.
// 0 DNA, 1 ring, 2 planet, 3 Mobius band, 4 ripple.
vec3 shapePoint(float k, vec4 r) {
  if (k < 0.5) {
    // DNA in its B form: beaded backbones, a major and a minor groove, and base pairs that
    // meet in the middle with a small gap.
    float turns = 3.2;
    float height = 2.5;
    float radius = 0.42;
    float groove = 2.35; // the second strand trails by less than half a turn, which opens the grooves
    if (r.y < 0.6) {
      float beads = 44.0;
      float s = (floor(r.x * beads) + 0.5 + (r.w - 0.5) * 0.35) / beads;
      float a = s * TAU * turns + (r.y < 0.3 ? 0.0 : groove);
      float ta = r.z * TAU;
      float tube = 0.065 * sqrt(fract(r.w * 7.0));
      vec3 centre = vec3(cos(a) * radius, (s - 0.5) * height, sin(a) * radius);
      return centre + vec3(cos(ta), sin(ta), sin(ta) * 0.6) * tube;
    } else if (r.y < 0.97) {
      float pairs = 30.0;
      float s = (floor(r.x * pairs) + 0.5) / pairs;
      float a = s * TAU * turns;
      vec3 one = vec3(cos(a) * radius, (s - 0.5) * height, sin(a) * radius);
      vec3 two = vec3(cos(a + groove) * radius, (s - 0.5) * height, sin(a + groove) * radius);
      float t = r.z < 0.5 ? r.z * 0.92 : 0.08 + r.z * 0.92;
      vec3 jitter = vec3(r.w - 0.5, fract(r.w * 13.0) - 0.5, fract(r.w * 29.0) - 0.5) * 0.028;
      return mix(one, two, t) + jitter;
    }
    float a = r.x * TAU;
    float rad = 0.62 + r.z * 0.3;
    return vec3(cos(a) * rad, (r.w - 0.5) * height * 1.05, sin(a) * rad);
  } else if (k < 1.5) {
    float a = r.x * TAU;
    float b = r.y * TAU;
    float tube = 0.22 * sqrt(r.z);
    return vec3((1.0 + tube * cos(b)) * cos(a), tube * sin(b), (1.0 + tube * cos(b)) * sin(a));
  } else if (k < 2.5) {
    // Planet: a beaded sphere and a tilted ring of ringlets around it.
    if (r.w < 0.66) {
      float z = r.x * 2.0 - 1.0;
      float a = r.y * TAU;
      float rr = sqrt(1.0 - z * z);
      return vec3(rr * cos(a), z, rr * sin(a)) * (0.58 + 0.04 * r.z);
    }
    float a = r.x * TAU;
    float rad = 0.88 + pow(r.y, 0.8) * 0.52 + 0.025 * sin(r.y * 40.0);
    return rotZ(vec3(cos(a) * rad, (r.z - 0.5) * 0.03, sin(a) * rad), 0.42);
  } else if (k < 3.5) {
    // Mobius band: one surface with a half twist.
    float u = r.x * TAU;
    float v = (r.y - 0.5) * 0.72;
    float lift = (r.z - 0.5) * 0.04;
    float c = cos(u * 0.5);
    return vec3((1.0 + v * c) * cos(u), v * sin(u * 0.5) + lift, (1.0 + v * c) * sin(u));
  }
  if (k > 4.5) {
    // Spine, seen from the side: twenty-four vertebrae on the sagittal S-curve. Each vertebra is
    // a short beaded body with a clear gap above and below, the discs sit in those gaps, and the
    // spinous processes fin out behind each body.
    float count = 24.0;
    float idx = floor(r.x * count);
    float vv = fract(r.x * count);
    float ang = r.y * TAU;
    float yc = ((idx + 0.5) / count - 0.5) * 2.3;
    float zc = 0.16 * sin(((idx + 0.5) / count) * TAU - 0.6) - 0.05;
    float xc = 0.03 * sin(((idx + 0.5) / count) * TAU * 2.0);
    if (r.w < 0.62) {
      // Vertebral body: a short cylinder of beads.
      float rad = 0.13 + 0.012 * sin(ang * 3.0);
      return vec3(xc, yc + (vv - 0.5) * 0.05, zc) + vec3(cos(ang) * rad, 0.0, sin(ang) * rad * 0.82);
    } else if (r.w < 0.78) {
      // Intervertebral disc: a thin, fuller ring in the gap just below this body.
      float yb = (idx / count - 0.5) * 2.3;
      float zb = 0.16 * sin((idx / count) * TAU - 0.6) - 0.05;
      float xb = 0.03 * sin((idx / count) * TAU * 2.0);
      return vec3(xb, yb + (r.z - 0.5) * 0.01, zb) + vec3(cos(ang) * 0.15, 0.0, sin(ang) * 0.13);
    }
    // Spinous process: a fin pointing back from each vertebra.
    float back = -0.17 - r.z * 0.13;
    return vec3(xc + (r.z - 0.5) * 0.02, yc + (vv - 0.5) * 0.06, zc + back);
  }
  // Ripple: beads gathered on concentric rings that rise and fall one after another, so a wave
  // travels outward from the centre like a drop landing in water.
  float rings = 8.0;
  float ring = floor(r.x * rings);
  float rad = r.w < 0.82 ? (ring + 0.6) / rings * 1.3 + (r.z - 0.5) * 0.05 : sqrt(r.z) * 1.3;
  float ang = r.y * TAU;
  float wave = 0.2 * sin(rad * 7.0 - uShapeSpin * 9.0) * exp(-rad * 0.55);
  return vec3(cos(ang) * rad, wave, sin(ang) * rad);
}

vec2 project(vec3 p, out float persp) {
  persp = 3.4 / (3.4 - p.z);
  return uCentre + vec2(p.x * uScale.x, -p.y * uScale.y) * persp;
}

void main() {
  float seed = aMeta.w;

  // The stream: each bead moves from the back of the body to the front, whole turns per loop.
  float flowPos = fract(aBody.x - uFlowTurns * uPhase);
  float life = smoothstep(1.0, 0.86, flowPos) * smoothstep(0.0, 0.12, flowPos);
  float s = pow(flowPos, 1.5);
  float u = uPhase - s * uBodyLength;

  vec3 centre = path(u);
  vec3 tangent = normalize(path(u + 0.003) - path(u - 0.003));
  vec3 normal = normalize(cross(tangent, vec3(0.0, 1.0, 0.0)));
  vec3 binormal = cross(normal, tangent);
  float breathe = 0.72 + 0.48 * sin(TAU * 2.0 * uPhase + s * 5.0 + seed * 2.0);
  float width = (0.05 + 0.24 * exp(-s * 2.4)) * breathe;
  float angle = aBody.z + TAU * aBody.w * uPhase;
  float spread = aBody.y * width * (aMeta.z > 0.5 ? 3.4 : 1.0);
  vec3 flock = centre + (cos(angle) * normal + sin(angle) * binormal) * spread;
  flock += tangent * 0.035 * sin(TAU * 3.0 * uPhase + seed * 6.0);

  float flockPersp;
  vec3 flockView = rotX(flock, uPitch);
  vec2 flockScreen = project(flockView, flockPersp);

  // Shape: the flock flies to an open spot in the hero and gathers there. Each shape turns
  // at its own pace and angle; the DNA spins around its own tilted axis.
  // Only part of the flock builds the shape (less for fine shapes like DNA), so its detail stays
  // crisp. A thin scattering drifts around it; the rest dissolve while the shape holds and grow
  // back when it releases.
  bool inShape = seed < uShapeShare;
  bool drifting = !inShape && seed < uShapeShare + 0.08;
  vec3 base;
  if (inShape) {
    base = shapePoint(uShape, aShape);
  } else {
    float cz = aShape.x * 2.0 - 1.0;
    float ca = aShape.y * TAU + uShapeSpin * 0.5;
    float cr = sqrt(1.0 - cz * cz);
    base = vec3(cr * cos(ca), cz * 0.8, cr * sin(ca)) * (1.35 + aShape.z * 0.95);
  }
  vec3 local;
  if (uShape < 0.5) local = rotX(rotZ(rotY(base, uShapeSpin * 1.5), -0.42), 0.12);
  else if (uShape < 1.5) local = rotX(rotY(base, uShapeSpin), 0.5);
  else if (uShape < 2.5) local = rotX(rotY(base, uShapeSpin * 0.8), 0.28);
  else if (uShape < 3.5) local = rotX(rotY(base, uShapeSpin), 0.6);
  else if (uShape < 4.5) local = rotX(rotY(base, uShapeSpin * 0.4), 0.62);
  else local = rotX(rotY(base, 0.5 + 0.3 * sin(uShapeSpin * 2.0)), 0.08);
  float localPersp = 3.4 / (3.4 - local.z * 0.6);
  vec2 shapeScreen = uShapeAnchor + vec2(local.x, -local.y) * uScale.y * 0.62 * localPersp;

  // Each bead starts at its own moment and eases in over part of the transition, so the shape
  // flows together and flows apart rather than snapping.
  float startAt = seed * 0.45;
  float t = clamp((uShapeWeight - startAt) / 0.55, 0.0, 1.0);
  float join = t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
  // Beads travel a curved arc between flock and shape, half curving one way, half the other.
  vec2 travel = shapeScreen - flockScreen;
  vec2 side = vec2(-travel.y, travel.x) * (seed < 0.5 ? 0.26 : -0.26);
  vec2 screen = mix(flockScreen, shapeScreen, join) + side * sin(join * PI);
  float z = mix(flockView.z, local.z * 0.6, join);
  float persp = mix(flockPersp, localPersp, join);
  float size = mix(life, inShape ? uShapeBead : (drifting ? 0.38 : 0.0), join);

  // Pointer: beads near it are drawn in and swirl around it, keeping their spacing.
  vec2 d = screen - uPointer;
  float dist = length(d);
  float influence = uActive * (1.0 - smoothstep(0.0, 240.0, dist));
  influence *= influence;
  float turn = influence * 0.9;
  float ct = cos(turn);
  float st = sin(turn);
  screen = uPointer + vec2(d.x * ct - d.y * st, d.x * st + d.y * ct) * (1.0 - 0.2 * influence);

  if (size < 0.02) {
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
    gl_PointSize = 0.0;
    return;
  }
  vec2 clip = screen / uResolution * 2.0 - 1.0;
  gl_Position = vec4(clip.x, -clip.y, clamp(-z * 0.3, -0.99, 0.99), 1.0);
  gl_PointSize = max(1.0, aMeta.x * persp * size * uDpr);

  // Depth fog, plus a stronger fade behind the headline so the text stays readable.
  float depth = clamp((z + 1.2) / 2.4, 0.0, 1.0);
  float behindText = 1.0 - smoothstep(uTextZone - 0.1, uTextZone + 0.06, screen.x / uResolution.x);
  vShade = aMeta.y;
  vFog = min(0.75, (1.0 - depth) * 0.4 + behindText * 0.42);
}
`;

const FRAGMENT = `
precision mediump float;
uniform vec3 uGround;
varying float vShade;
varying float vFog;

void main() {
  vec2 c = gl_PointCoord * 2.0 - 1.0;
  float r2 = dot(c, c);
  if (r2 > 1.0) discard;
  // A matte bead under a soft studio light from the top left.
  vec3 n = vec3(c.x, -c.y, sqrt(1.0 - r2));
  vec3 light = normalize(vec3(-0.35, 0.65, 0.68));
  float diffuse = max(dot(n, light), 0.0);
  float spec = pow(max(dot(reflect(-light, n), vec3(0.0, 0.0, 1.0)), 0.0), 26.0);
  float rim = pow(1.0 - n.z, 2.0);
  vec3 dark = vec3(0.32, 0.36, 0.42);
  vec3 bright = vec3(0.76, 0.79, 0.83);
  vec3 base = mix(dark, bright, vShade);
  vec3 colour = base * (0.42 + 0.64 * diffuse) + spec * 0.2 - rim * 0.1;
  colour = mix(colour, uGround, vFog);
  gl_FragColor = vec4(colour, 1.0);
}
`;

function compile(gl: WebGLRenderingContext, type: number, source: string): WebGLShader {
  const shader = gl.createShader(type);
  if (!shader) throw new Error('Could not create a shader.');
  gl.shaderSource(shader, source);
  gl.compileShader(shader);
  if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
    const log = gl.getShaderInfoLog(shader);
    gl.deleteShader(shader);
    throw new Error(`Shader did not compile: ${log}`);
  }
  return shader;
}

function gauss(rand: () => number): number {
  const u = Math.max(1e-6, rand());
  return Math.sqrt(-2 * Math.log(u)) * Math.cos(Math.PI * 2 * rand());
}

/** Per-bead data: place in the stream, churn, shape placement, size and shade. */
function buildFlock(count: number): { body: Float32Array; meta: Float32Array; shape: Float32Array } {
  const rand = random(8080);
  const body = new Float32Array(count * 4);
  const meta = new Float32Array(count * 4);
  const shape = new Float32Array(count * 4);
  for (let i = 0; i < count; i++) {
    const stray = rand() < 0.05;
    body[i * 4] = rand();
    body[i * 4 + 1] = Math.min(1.6, Math.abs(gauss(rand)) * 0.55 + rand() * 0.15);
    body[i * 4 + 2] = rand() * Math.PI * 2;
    // Whole turns per loop, either way round, so the churn loops seamlessly.
    body[i * 4 + 3] = (1 + Math.floor(rand() * 3)) * (rand() < 0.5 ? -1 : 1);

    meta[i * 4] = 2.0 + 9.5 * Math.pow(rand(), 2.6);
    meta[i * 4 + 1] = 0.25 + rand() * 0.75;
    meta[i * 4 + 2] = stray ? 1 : 0;
    meta[i * 4 + 3] = rand();

    for (let k = 0; k < 4; k++) shape[i * 4 + k] = rand();
  }
  return { body, meta, shape };
}

function hexToRgb(hex: string): [number, number, number] {
  const value = parseInt(hex.replace('#', ''), 16);
  return [((value >> 16) & 255) / 255, ((value >> 8) & 255) / 255, (value & 255) / 255];
}

function webglAvailable(): boolean {
  try {
    return !!document.createElement('canvas').getContext('webgl');
  } catch {
    return false;
  }
}

export default function Swarm({
  count = 60000,
  loopSeconds = 30,
  shapeEvery = 10,
  shapeHold = 6,
  gatherSeconds = 4.2,
  releaseSeconds = 4.6,
  ground = '#d9dbde',
  textZone = 0.46,
}: SwarmProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const pausedRef = useRef(false);
  const [paused, setPaused] = useState(false);
  const [fallback, setFallback] = useState(() => typeof document !== 'undefined' && !webglAvailable());

  useEffect(() => {
    if (fallback) return undefined;
    const canvas = canvasRef.current;
    if (!canvas) return undefined;

    const reduceMotion = matchMedia('(prefers-reduced-motion: reduce)').matches;
    const { body, meta, shape } = buildFlock(count);
    const groundRgb = hexToRgb(ground);

    let gl: WebGLRenderingContext | null = null;
    let uniforms: Record<string, WebGLUniformLocation | null> = {};
    let frame = 0;
    let lost = false;
    let width = 0;
    let height = 0;
    let dpr = 1;
    let visible = true;
    const pointer = { x: 0, y: 0, active: false };
    let active = 0;
    let start = performance.now();
    let last = start;
    let pausedAt = 0;

    // Shape timeline: fly, gather into a random shape, hold, release back into flight.
    // Progress runs 0 to 1 at an even pace; each bead eases over its own part of it in the shader.
    type Stage = 'fly' | 'gather' | 'hold' | 'release';
    let stage: Stage = 'fly';
    let shapeIndex = Math.floor(Math.random() * SHAPES);
    let shapeProgress = 0;
    // The first shape gathers a few seconds after load, so a visitor sees one early.
    let stageClock = Math.max(0, shapeEvery - 3);
    let shapeSpin = 0;

    const init = (): boolean => {
      gl = canvas.getContext('webgl', { antialias: true, alpha: true, premultipliedAlpha: true });
      if (!gl) return false;
      let program: WebGLProgram | null;
      try {
        program = gl.createProgram();
        if (!program) return false;
        gl.attachShader(program, compile(gl, gl.VERTEX_SHADER, VERTEX));
        gl.attachShader(program, compile(gl, gl.FRAGMENT_SHADER, FRAGMENT));
        gl.linkProgram(program);
        if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
          throw new Error(`Program did not link: ${gl.getProgramInfoLog(program)}`);
        }
      } catch (error) {
        console.warn('[swarm] WebGL setup failed, using the canvas version.', error);
        return false;
      }
      gl.useProgram(program);
      const attach = (name: string, data: Float32Array) => {
        if (!gl || !program) return;
        const location = gl.getAttribLocation(program, name);
        if (location < 0) return;
        gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
        gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
        gl.enableVertexAttribArray(location);
        gl.vertexAttribPointer(location, 4, gl.FLOAT, false, 0, 0);
      };
      attach('aBody', body);
      attach('aMeta', meta);
      attach('aShape', shape);
      uniforms = {};
      for (const name of [
        'uPhase', 'uBodyLength', 'uFlowTurns', 'uPitch', 'uResolution', 'uCentre', 'uScale', 'uPointer',
        'uActive', 'uDpr', 'uShape', 'uShapeWeight', 'uShapeSpin', 'uTextZone', 'uGround', 'uShapeAnchor',
        'uShapeShare', 'uShapeBead',
      ]) {
        uniforms[name] = gl.getUniformLocation(program, name);
      }
      gl.enable(gl.DEPTH_TEST);
      gl.depthFunc(gl.LESS);
      gl.disable(gl.BLEND);
      gl.clearColor(0, 0, 0, 0);
      return true;
    };

    const resize = () => {
      const rect = canvas.getBoundingClientRect();
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = Math.max(1, rect.width);
      height = Math.max(1, rect.height);
      canvas.width = Math.round(width * dpr);
      canvas.height = Math.round(height * dpr);
    };

    const advanceShapes = (seconds: number, step: number) => {
      stageClock += seconds;
      shapeSpin += 0.0045 * step;
      if (stage === 'fly' && stageClock > shapeEvery) {
        let next = Math.floor(Math.random() * SHAPES);
        if (next === shapeIndex) next = (next + 1 + Math.floor(Math.random() * (SHAPES - 1))) % SHAPES;
        shapeIndex = next;
        stage = 'gather';
        stageClock = 0;
      } else if (stage === 'gather') {
        shapeProgress = Math.min(1, stageClock / gatherSeconds);
        if (shapeProgress >= 1) {
          stage = 'hold';
          stageClock = 0;
        }
      } else if (stage === 'hold' && stageClock > shapeHold) {
        stage = 'release';
        stageClock = 0;
      } else if (stage === 'release') {
        shapeProgress = Math.max(0, 1 - stageClock / releaseSeconds);
        if (shapeProgress <= 0) {
          stage = 'fly';
          stageClock = 0;
        }
      }
    };

    const render = (clock: number, step: number, seconds: number) => {
      if (!gl || lost) return;
      if (!reduceMotion) advanceShapes(seconds, step);
      active += ((pointer.active ? 1 : 0) - active) * (1 - Math.pow(1 - 0.05, step));

      gl.viewport(0, 0, canvas.width, canvas.height);
      gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
      gl.uniform1f(uniforms.uPhase, clock / loopSeconds);
      gl.uniform1f(uniforms.uBodyLength, 0.42);
      gl.uniform1f(uniforms.uFlowTurns, 3);
      gl.uniform1f(uniforms.uPitch, 0.55);
      gl.uniform2f(uniforms.uResolution, width, height);
      // The loop spans the hero, centred a little right so the flock spends less time behind the text.
      gl.uniform2f(uniforms.uCentre, width * 0.58, height * 0.52);
      gl.uniform2f(uniforms.uScale, width * 0.36, height * 0.46);
      gl.uniform2f(uniforms.uShapeAnchor, width * 0.73, height * 0.5);
      gl.uniform2f(uniforms.uPointer, pointer.x, pointer.y);
      gl.uniform1f(uniforms.uActive, active);
      gl.uniform1f(uniforms.uDpr, dpr);
      gl.uniform1f(uniforms.uShape, shapeIndex);
      gl.uniform1f(uniforms.uShapeWeight, shapeProgress);
      gl.uniform1f(uniforms.uShapeShare, SHAPE_SHARE[shapeIndex]);
      gl.uniform1f(uniforms.uShapeBead, SHAPE_BEAD[shapeIndex]);
      gl.uniform1f(uniforms.uShapeSpin, shapeSpin);
      gl.uniform1f(uniforms.uTextZone, textZone);
      gl.uniform3f(uniforms.uGround, groundRgb[0], groundRgb[1], groundRgb[2]);
      gl.drawArrays(gl.POINTS, 0, count);
    };

    const draw = (now: number) => {
      frame = requestAnimationFrame(draw);
      if (!visible || document.hidden || lost) {
        last = now;
        return;
      }
      if (pausedRef.current) {
        if (!pausedAt) pausedAt = now;
        last = now;
        return;
      }
      if (pausedAt) {
        start += now - pausedAt;
        pausedAt = 0;
      }
      const elapsed = Math.min(0.1, (now - last) / 1000);
      last = now;
      render(((now - start) / 1000) % loopSeconds, elapsed * 60, elapsed);
    };

    const onMove = (event: PointerEvent) => {
      const rect = canvas.getBoundingClientRect();
      pointer.x = event.clientX - rect.left;
      pointer.y = event.clientY - rect.top;
      pointer.active = pointer.x >= 0 && pointer.y >= 0 && pointer.x <= rect.width && pointer.y <= rect.height;
    };
    const onLeave = () => {
      pointer.active = false;
    };
    const onLost = (event: Event) => {
      event.preventDefault();
      lost = true;
    };
    const onRestored = () => {
      lost = false;
      if (!init()) setFallback(true);
    };

    resize();
    if (!init()) {
      setFallback(true);
      return undefined;
    }
    const observer = new ResizeObserver(() => {
      resize();
      if (reduceMotion) render(0, 1, 0);
    });
    observer.observe(canvas);
    const visibility = new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting;
    });
    visibility.observe(canvas);
    window.addEventListener('pointermove', onMove);
    document.documentElement.addEventListener('pointerleave', onLeave);
    canvas.addEventListener('webglcontextlost', onLost);
    canvas.addEventListener('webglcontextrestored', onRestored);

    if (reduceMotion) render(0, 1, 0);
    else frame = requestAnimationFrame(draw);

    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
      visibility.disconnect();
      window.removeEventListener('pointermove', onMove);
      document.documentElement.removeEventListener('pointerleave', onLeave);
      canvas.removeEventListener('webglcontextlost', onLost);
      canvas.removeEventListener('webglcontextrestored', onRestored);
    };
  }, [fallback, count, loopSeconds, shapeEvery, shapeHold, gatherSeconds, releaseSeconds, ground, textZone]);

  const togglePause = () => {
    pausedRef.current = !pausedRef.current;
    setPaused(pausedRef.current);
  };

  if (fallback) return <ParticleCloud centreX={0.7} />;

  return (
    <div style={{ position: 'relative', width: '100%', height: '100%' }}>
      <canvas ref={canvasRef} aria-hidden="true" style={{ width: '100%', height: '100%', display: 'block' }} />
      <button
        type="button"
        onClick={togglePause}
        aria-pressed={paused}
        aria-label={paused ? 'Play the particle animation' : 'Pause the particle animation'}
        style={{
          position: 'absolute',
          right: 24,
          bottom: 24,
          padding: '6px 10px',
          border: '1px solid #b9bec6',
          borderRadius: 6,
          background: 'rgba(255, 255, 255, 0.55)',
          color: '#3d434d',
          font: '500 11px ui-monospace, Consolas, monospace',
          letterSpacing: '0.06em',
          cursor: 'pointer',
          pointerEvents: 'auto',
        }}
      >
        {paused ? 'Play' : 'Pause'}
      </button>
    </div>
  );
}
