import '@testing-library/jest-dom/vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import { App } from '../App';

afterEach(() => {
  cleanup();
});

describe('mentor-portal', () => {
  it('renders mentor login screen with mentor branding', () => {
    render(
      <MemoryRouter initialEntries={['/login']}>
        <App skipInitialRefresh />
      </MemoryRouter>,
    );

    expect(screen.getByText('Mentor / Senior Portal')).toBeInTheDocument();
    expect(screen.getByText('Mentor / Senior Sign In')).toBeInTheDocument();
  });
});
