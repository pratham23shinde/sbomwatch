import { useLayoutEffect, useRef, type ReactElement } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import AnimatedList from './bits/AnimatedList';
import BlurText from './bits/BlurText';
import CountUp from './bits/CountUp';
import FadeContent from './bits/FadeContent';
import GradientText from './bits/GradientText';
import Magnet from './bits/Magnet';
import ShinyText from './bits/ShinyText';
import SpotlightCard from './bits/SpotlightCard';
import SplitText from './bits/SplitText';
import TargetCursor from './bits/TargetCursor';
import Aurora from './bits/Aurora';
import ParticleCloud from './particles3d/ParticleCloud';
import Swarm from './particles3d/Swarm';
import LightRays from './bits/LightRays';

/** Props arrive from Angular as plain JSON, so they are typed loosely here. */
type Props = Record<string, any>;
type Render = (props: Props, slot: HTMLElement | null) => ReactElement;

/**
 * Moves the Angular-projected nodes into a React-owned element on mount, and back out on
 * cleanup, so Angular keeps ownership of its own DOM. Nothing is cloned.
 */
function SlotMount({ node }: { node: HTMLElement | null }) {
  const ref = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const target = ref.current;
    if (!target || !node) return undefined;
    while (node.firstChild) target.appendChild(node.firstChild);
    return () => {
      while (target.firstChild) node.appendChild(target.firstChild);
    };
  }, [node]);
  return <div ref={ref} style={{ display: 'contents' }} />;
}

/** Every React Bits component the console uses, by the name Angular asks for. */
const REGISTRY: Record<string, Render> = {
  'blur-text': (p) => <BlurText {...(p as any)} />,
  'split-text': (p) => <SplitText {...(p as any)} />,
  'shiny-text': (p) => <ShinyText {...(p as any)} />,
  'gradient-text': (p) => <GradientText {...(p as any)}>{p.text}</GradientText>,
  'count-up': (p) => <CountUp {...(p as any)} />,
  'animated-list': (p) => <AnimatedList {...(p as any)} />,
  'spotlight-card': (p, slot) => (
    <SpotlightCard {...(p as any)}>
      <SlotMount node={slot} />
    </SpotlightCard>
  ),
  'fade-content': (p, slot) => (
    <FadeContent {...(p as any)}>
      <SlotMount node={slot} />
    </FadeContent>
  ),
  'target-cursor': (p) => <TargetCursor {...(p as any)} />,
  aurora: (p) => <Aurora {...(p as any)} />,
  'particle-cloud': (p) => <ParticleCloud {...(p as any)} />,
  swarm: (p) => <Swarm {...(p as any)} />,
  'light-rays': (p) => <LightRays {...(p as any)} />,
  magnet: (p, slot) => (
    <Magnet {...(p as any)}>
      <SlotMount node={slot} />
    </Magnet>
  ),
};

const roots = new WeakMap<Element, Root>();

/** Mounts the named React Bits component into `element`. `slot` holds Angular content to wrap. */
function mount(element: HTMLElement, name: string, props: Props = {}, slot: HTMLElement | null = null): boolean {
  const render = REGISTRY[name];
  if (!render) return false;
  unmount(element);
  const root = createRoot(element);
  root.render(render(props, slot));
  roots.set(element, root);
  return true;
}

/** Unmounts whatever `mount` put in `element`. Safe to call twice. */
function unmount(element: Element): void {
  const root = roots.get(element);
  if (root) {
    root.unmount();
    roots.delete(element);
  }
}

declare global {
  interface Window {
    SbomReact?: {
      mount: typeof mount;
      unmount: typeof unmount;
      components: string[];
    };
  }
}

window.SbomReact = { mount, unmount, components: Object.keys(REGISTRY) };
