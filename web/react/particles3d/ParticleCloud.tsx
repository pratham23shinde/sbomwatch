import { useEffect, useRef, useState } from 'react';

/**
 * A dense swarm of shaded particles in three sizes, forming natural forms: a human DNA
 * double helix with base-pair rungs, a folded brain, a tornado, a nautilus shell, a sunflower
 * sphere and a galaxy. The swarm cycles through the forms on a seamless loop. It follows the
 * pointer with a slow spring, so it trails rather than snaps, and it thickens while the pointer
 * is near. A pause control sits in the corner, and reduced motion holds a still frame.
 */
export interface ParticleCloudProps {
  count?: number;
  loopSeconds?: number;
  scale?: number;
  tones?: string[];
  opacity?: number;
  centreX?: number;
}

const TAU = Math.PI * 2;
const PATTERNS = 6;
/** Diameters in CSS pixels before perspective: small, medium and large particles. */
const SIZES = [1.6, 2.8, 4.6];

function random(seed: number): () => number {
  let state = seed >>> 0;
  return () => {
    state = (Math.imul(state, 1664525) + 1013904223) >>> 0;
    return state / 4294967296;
  };
}

/** A shaded sphere: a lit highlight at the top left, a darker body, and a soft edge. */
function sphereSprite(tone: string): HTMLCanvasElement {
  const size = 64;
  const sprite = document.createElement('canvas');
  sprite.width = size;
  sprite.height = size;
  const ctx = sprite.getContext('2d');
  if (!ctx) return sprite;
  const gradient = ctx.createRadialGradient(size * 0.36, size * 0.32, 1, size * 0.5, size * 0.5, size * 0.5);
  gradient.addColorStop(0, 'rgba(255, 255, 255, 1)');
  gradient.addColorStop(0.3, tone);
  gradient.addColorStop(0.8, 'rgba(20, 25, 33, 0.8)');
  gradient.addColorStop(1, 'rgba(20, 25, 33, 0)');
  ctx.fillStyle = gradient;
  ctx.beginPath();
  ctx.arc(size / 2, size / 2, size / 2, 0, TAU);
  ctx.fill();
  return sprite;
}

/**
 * Position on a form. `u` runs 0 to 1 across the swarm, `seed` is fixed per particle, and `n`
 * is the swarm size. Each form is scaled to about radius one.
 */
function formPoint(form: number, u: number, seed: number, n: number, out: number[]): void {
  if (form === 0) {
    // Human DNA: two backbone strands with base-pair rungs joining them, about ten bases a turn.
    const a = u * TAU * 4.2;
    const y = (u * 2 - 1) * 1.25;
    const R = 0.42;
    if (seed > 0.45) {
      // Rung: a point on the line between the two strands at the same angle.
      const t = (seed - 0.45) / 0.55;
      const x1 = Math.cos(a) * R;
      const z1 = Math.sin(a) * R;
      const x2 = Math.cos(a + Math.PI) * R;
      const z2 = Math.sin(a + Math.PI) * R;
      out[0] = x1 + (x2 - x1) * t;
      out[1] = y;
      out[2] = z1 + (z2 - z1) * t;
    } else {
      const strand = seed > 0.22 ? Math.PI : 0;
      const jitter = 1 + (seed - 0.11) * 0.08;
      out[0] = Math.cos(a + strand) * R * jitter;
      out[1] = y + (seed - 0.11) * 0.04;
      out[2] = Math.sin(a + strand) * R * jitter;
    }
  } else if (form === 1) {
    // Brain: an ellipsoid wrinkled by interfering waves, split down the middle.
    const theta = u * TAU * 9;
    const phi = Math.acos(1 - 2 * seed);
    const fold =
      1 +
      0.13 * Math.sin(7 * theta + 3 * Math.sin(5 * phi)) * Math.cos(4 * phi) +
      0.07 * Math.sin(13 * theta - 9 * phi);
    let x = Math.sin(phi) * Math.cos(theta) * fold;
    let y = Math.cos(phi) * fold * 0.78;
    const z = Math.sin(phi) * Math.sin(theta) * fold * 0.9;
    // The longitudinal fissure: a shallow groove along the top centre.
    if (y > 0) y -= 0.14 * Math.exp(-(x * x) / 0.004) * y;
    out[0] = x;
    out[1] = y;
    out[2] = z;
  } else if (form === 2) {
    // Tornado: a funnel, narrow at the base and wide at the top, spiralling upward.
    const y = (u * 2 - 1) * 1.15;
    const level = (y + 1.15) / 2.3;
    const radius = (0.06 + 0.62 * Math.pow(level, 1.6)) * (0.8 + 0.4 * seed);
    const theta = u * TAU * 6 + seed * 0.7;
    out[0] = Math.cos(theta) * radius;
    out[1] = y;
    out[2] = Math.sin(theta) * radius;
  } else if (form === 3) {
    // Nautilus: a logarithmic spiral shell, thickened by the seed.
    const theta = u * TAU * 4.5;
    const radius = 0.085 * Math.exp(0.2 * theta) * (0.9 + 0.2 * seed);
    out[0] = Math.cos(theta) * radius;
    out[1] = (u - 0.5) * 1.1 + (seed - 0.5) * 0.12 * radius;
    out[2] = Math.sin(theta) * radius;
  } else if (form === 4) {
    // Sunflower sphere: golden-angle packing, evenly spread over the surface.
    const i = Math.floor(u * n);
    const phi = Math.acos(1 - (2 * (i + 0.5)) / n);
    const theta = i * 2.399963;
    const shell = 1 + (seed - 0.5) * 0.05;
    out[0] = Math.sin(phi) * Math.cos(theta) * shell;
    out[1] = Math.cos(phi) * shell;
    out[2] = Math.sin(phi) * Math.sin(theta) * shell;
  } else {
    // Galaxy: two spiral arms in a thin disc, with a bulge at the centre.
    const arm = seed > 0.5 ? 0 : Math.PI;
    const r = Math.pow(u, 0.7) * 1.1;
    const theta = 3.2 * Math.log(1 + r * 5) + arm + (seed - 0.5) * 0.5;
    out[0] = Math.cos(theta) * r;
    out[1] = (seed - 0.5) * 0.08 * Math.exp(-2 * r);
    out[2] = Math.sin(theta) * r;
  }
}

export default function ParticleCloud({
  count = 9000,
  loopSeconds = 36,
  scale = 0.3,
  tones = ['#e6eaf0', '#b8bfca', '#808a9a', '#4d5665'],
  opacity = 0.95,
  centreX = 0.72,
}: ParticleCloudProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const pausedRef = useRef(false);
  const [paused, setPaused] = useState(false);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return undefined;
    const ctx = canvas.getContext('2d');
    if (!ctx) return undefined;

    const reduceMotion = matchMedia('(prefers-reduced-motion: reduce)').matches;
    const sprites = tones.map(sphereSprite);

    // Per-particle data, fixed for the life of the swarm.
    const rand = random(19);
    const seeds = new Float32Array(count);
    const us = new Float32Array(count);
    const sizeClass = new Uint8Array(count);
    const toneIndex = new Uint8Array(count);
    for (let i = 0; i < count; i++) {
      seeds[i] = rand();
      us[i] = (i + 0.5) / count;
      const r = rand();
      sizeClass[i] = r < 0.6 ? 0 : r < 0.9 ? 1 : 2;
      toneIndex[i] = Math.floor(rand() * tones.length) % tones.length;
    }

    // Precomputed form targets: one set of 3D positions per form per particle.
    const forms: Float32Array[] = [];
    const tmp = [0, 0, 0];
    for (let k = 0; k < PATTERNS; k++) {
      const arr = new Float32Array(count * 3);
      for (let i = 0; i < count; i++) {
        formPoint(k, us[i], seeds[i], count, tmp);
        arr[i * 3] = tmp[0];
        arr[i * 3 + 1] = tmp[1];
        arr[i * 3 + 2] = tmp[2];
      }
      forms.push(arr);
    }

    // Screen state per particle: position and velocity.
    const sx = new Float32Array(count);
    const sy = new Float32Array(count);
    const vx = new Float32Array(count);
    const vy = new Float32Array(count);
    const placed = new Uint8Array(count);

    let width = 0;
    let height = 0;
    let dpr = 1;
    let visible = true;
    let frame = 0;
    const pointer = { x: 0, y: 0, active: false };
    let centrePx = 0;
    let centrePy = 0;
    let density = 0.5;
    let quality = 1;
    let travelOffset = 0; // eased pointer travel, which nudges the form cycle
    let travelTarget = 0;
    let frameMs = 16;
    let pausedAt = 0;
    let start = performance.now();
    let last = start;
    const blend: number[] = new Array(PATTERNS).fill(0);
    const sample: number[] = [0, 0, 0];

    const resize = () => {
      const rect = canvas.getBoundingClientRect();
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = rect.width;
      height = rect.height;
      canvas.width = Math.round(width * dpr);
      canvas.height = Math.round(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      centrePx = width * centreX;
      centrePy = height * 0.5;
    };

    const onMove = (event: PointerEvent) => {
      const rect = canvas.getBoundingClientRect();
      const x = event.clientX - rect.left;
      const y = event.clientY - rect.top;
      if (pointer.active) travelTarget += Math.hypot(x - pointer.x, y - pointer.y);
      pointer.x = x;
      pointer.y = y;
      pointer.active = x >= -60 && y >= -60 && x <= rect.width + 60 && y <= rect.height + 60;
    };
    const onLeave = () => {
      pointer.active = false;
    };

    /** Draws one frame at the given loop clock (seconds) and the current swarm state. */
    const render = (clock: number, step: number) => {
      const loopPhase = clock / loopSeconds;
      const yaw = loopPhase * TAU;
      // Form blend: the loop cycles every form once, pointer travel nudges it a little further.
      travelOffset += (travelTarget - travelOffset) * Math.min(1, 0.02 * step);
      const cycle = loopPhase * PATTERNS + travelOffset / 2600;
      let blendSum = 0;
      for (let k = 0; k < PATTERNS; k++) {
        const d = ((cycle - k) % PATTERNS + PATTERNS) % PATTERNS;
        const w = Math.pow(1 + Math.cos((d / PATTERNS) * TAU), 2);
        blend[k] = w;
        blendSum += w;
      }
      for (let k = 0; k < PATTERNS; k++) blend[k] /= blendSum;

      // The swarm drifts toward the pointer slowly, and home when the pointer leaves.
      const goalX = pointer.active ? pointer.x : width * centreX;
      const goalY = pointer.active ? pointer.y : height * 0.5;
      const follow = 1 - Math.pow(1 - 0.028, step);
      centrePx += (goalX - centrePx) * follow;
      centrePy += (goalY - centrePy) * follow;

      // Density rises while the pointer is active; quality drops the count if frames run slow.
      const goalDensity = pointer.active ? 1 : 0.5;
      density += (goalDensity - density) * (1 - Math.pow(0.97, step));
      const shown = Math.floor(density * quality * count);

      const size = Math.min(width, height) * scale;
      const cosY = Math.cos(yaw);
      const sinY = Math.sin(yaw);
      const focal = 2.8;
      const spring = 1 - Math.pow(1 - 0.05, step);
      const damping = Math.pow(0.86, step);
      const maxSpeed = 8;

      ctx.clearRect(0, 0, width, height);

      for (let i = 0; i < count; i++) {
        if (i >= shown) {
          placed[i] = 0;
          continue;
        }
        let x = 0;
        let y = 0;
        let z = 0;
        for (let k = 0; k < PATTERNS; k++) {
          const w = blend[k];
          const base = i * 3;
          const t = forms[k];
          x += t[base] * w;
          y += t[base + 1] * w;
          z += t[base + 2] * w;
        }
        const xr = x * cosY + z * sinY;
        const zr = -x * sinY + z * cosY;
        const perspective = focal / (focal - zr);
        const goalSx = centrePx + xr * size * perspective;
        const goalSy = centrePy + y * size * perspective;

        if (!placed[i]) {
          sx[i] = goalSx;
          sy[i] = goalSy;
          vx[i] = 0;
          vy[i] = 0;
          placed[i] = 1;
        }

        // Spring toward the form, with a gentle pull toward the pointer for nearby particles.
        let ax = (goalSx - sx[i]) * spring;
        let ay = (goalSy - sy[i]) * spring;
        if (pointer.active) {
          const dx = pointer.x - sx[i];
          const dy = pointer.y - sy[i];
          const dist = Math.hypot(dx, dy);
          if (dist < 180 && dist > 0.001) {
            const f = (1 - dist / 180) * 0.12;
            ax += (dx / dist) * f;
            ay += (dy / dist) * f;
          }
        }
        vx[i] = Math.max(-maxSpeed, Math.min(maxSpeed, (vx[i] + ax * step) * damping));
        vy[i] = Math.max(-maxSpeed, Math.min(maxSpeed, (vy[i] + ay * step) * damping));
        sx[i] += vx[i] * step;
        sy[i] += vy[i] * step;

        const depth = Math.min(1, Math.max(0, (zr + 1) / 2));
        const sizeBase = SIZES[sizeClass[i]];
        const dot = sizeBase * (0.7 + 0.6 * depth) * perspective;
        const tone = toneIndex[i];
        ctx.globalAlpha = opacity * (0.3 + 0.7 * depth);
        ctx.drawImage(sprites[tone], sx[i] - dot / 2, sy[i] - dot / 2, dot, dot);
      }
      ctx.globalAlpha = 1;
    };

    const draw = (now: number) => {
      frame = requestAnimationFrame(draw);
      if (!visible || document.hidden) {
        last = now;
        return;
      }
      if (pausedRef.current) {
        if (!pausedAt) pausedAt = now;
        last = now;
        return;
      }
      if (pausedAt) {
        // Resume where the loop stopped, so nothing jumps.
        start += now - pausedAt;
        pausedAt = 0;
      }
      const dtMs = now - last;
      last = now;
      const step = Math.min(3, dtMs / (1000 / 60));
      // Adaptive quality: if frames run slow, draw fewer particles rather than stutter.
      frameMs = frameMs * 0.9 + dtMs * 0.1;
      if (frameMs > 22) quality = Math.max(0.55, quality * 0.98);
      else if (frameMs < 15) quality = Math.min(1, quality * 1.01);
      render(((now - start) / 1000) % loopSeconds, step);
    };

    resize();
    if (reduceMotion) {
      // Still frame: the swarm rests in its first form with nothing moving.
      density = 1;
      render(0, 1);
    }
    const observer = new ResizeObserver(() => {
      resize();
      if (reduceMotion) render(0, 1);
    });
    observer.observe(canvas);
    const visibility = new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting;
    });
    visibility.observe(canvas);
    window.addEventListener('pointermove', onMove);
    canvas.addEventListener('pointerleave', onLeave);
    if (!reduceMotion) frame = requestAnimationFrame(draw);

    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
      visibility.disconnect();
      window.removeEventListener('pointermove', onMove);
      canvas.removeEventListener('pointerleave', onLeave);
    };
  }, [count, loopSeconds, scale, tones, opacity, centreX]);

  const togglePause = () => {
    pausedRef.current = !pausedRef.current;
    setPaused(pausedRef.current);
  };

  return (
    <div style={{ position: 'relative', width: '100%', height: '100%' }}>
      <canvas ref={canvasRef} aria-hidden="true" style={{ width: '100%', height: '100%', display: 'block' }} />
      <button
        type="button"
        onClick={togglePause}
        aria-pressed={paused}
        style={{
          position: 'absolute',
          right: 24,
          bottom: 24,
          padding: '6px 10px',
          border: '1px solid #2c323c',
          borderRadius: 6,
          background: 'transparent',
          color: '#b9bec8',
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
