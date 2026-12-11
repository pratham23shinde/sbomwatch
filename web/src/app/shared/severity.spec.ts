import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { SeverityPill } from './severity';

@Component({
  imports: [SeverityPill],
  template: `<app-severity [severity]="level" />`,
})
class Host {
  level: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW' = 'CRITICAL';
}

describe('SeverityPill', () => {
  it('shows the word and the level class, so colour is never the only signal', () => {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    const pill: HTMLElement = fixture.nativeElement.querySelector('.pill');
    expect(pill.textContent?.trim()).toBe('Critical');
    expect(pill.classList.contains('CRITICAL')).toBe(true);
  });
});
