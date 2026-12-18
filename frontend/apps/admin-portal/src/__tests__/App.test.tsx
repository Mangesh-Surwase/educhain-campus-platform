import '@testing-library/jest-dom/vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import { App } from '../App';

afterEach(() => {
  cleanup();
});

describe('admin-portal', () => {
  it('renders faculty admin 2FA login page', () => {
    render(
      <MemoryRouter initialEntries={['/login']}>
        <App skipInitialRefresh />
      </MemoryRouter>,
    );

    expect(screen.getByText('Faculty Admin Portal')).toBeInTheDocument();
    expect(screen.getByText('Faculty Admin Sign In')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Continue to Verification' })).toBeInTheDocument();
  });
});
