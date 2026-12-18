import '@testing-library/jest-dom/vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import { App } from '../App';

afterEach(() => {
  cleanup();
});

describe('student-portal', () => {
  it('renders public storytelling landing page at / when unauthenticated', () => {
    render(
      <MemoryRouter initialEntries={['/']}>
        <App skipInitialRefresh />
      </MemoryRouter>,
    );

    expect(
      screen.getByRole('heading', { name: /Learn faster from campus peers & placed seniors/i }),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Create Student Account/i })).toBeInTheDocument();
  });

  it('renders student registration form with PRN, department, year, and division', () => {
    render(
      <MemoryRouter initialEntries={['/register']}>
        <App skipInitialRefresh />
      </MemoryRouter>,
    );

    expect(screen.getByText('Student Portal')).toBeInTheDocument();
    expect(screen.getByLabelText('Full Name')).toBeInTheDocument();
    expect(screen.getByLabelText('College Email')).toBeInTheDocument();
    expect(screen.getByLabelText('PRN / Roll Number')).toBeInTheDocument();
    expect(screen.getByLabelText('Department')).toBeInTheDocument();
    expect(screen.getByLabelText('Academic Year')).toBeInTheDocument();
    expect(screen.getByLabelText('Division')).toBeInTheDocument();
  });
});
