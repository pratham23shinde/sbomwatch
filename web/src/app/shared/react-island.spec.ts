import { TestBed } from '@angular/core/testing';
import { ReactIsland } from './react-island';

describe('ReactIsland', () => {
  afterEach(() => {
    delete window.SbomReact;
  });

  function create(name: string, props: Record<string, unknown> = {}) {
    const fixture = TestBed.createComponent(ReactIsland);
    fixture.componentRef.setInput('name', name);
    fixture.componentRef.setInput('props', props);
    fixture.detectChanges();
    return fixture;
  }

  it('keeps projected content visible when the React bundle is unavailable', async () => {
    const fixture = create('blur-text');
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(fixture.nativeElement.querySelector('.rb-host')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.rb-slot')).not.toBeNull();
  });

  it('mounts the named component into its host and unmounts it on destroy', async () => {
    const mount = vi.fn().mockReturnValue(true);
    const unmount = vi.fn();
    window.SbomReact = { mount, unmount, components: ['count-up'] };

    const fixture = create('count-up', { to: 4 });
    await new Promise((resolve) => setTimeout(resolve, 0));

    const host = fixture.nativeElement.querySelector('.rb-host') as HTMLElement;
    const slot = fixture.nativeElement.querySelector('.rb-slot') as HTMLElement;
    expect(mount).toHaveBeenCalledWith(host, 'count-up', { to: 4 }, slot);

    fixture.destroy();
    expect(unmount).toHaveBeenCalledWith(host);
  });
});
