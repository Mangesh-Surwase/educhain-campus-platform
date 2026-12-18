import '@testing-library/jest-dom/vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  Alert,
  AmbientBackdrop,
  AnimatedCounter,
  Badge,
  Button,
  Card,
  CollaborationHeroSvg,
  EduChainLogo,
  EmptyCalendarSvg,
  EmptyInboxSvg,
  EmptySearchSvg,
  EmptyState,
  Input,
  LikeBurstButton,
  LiveBroadcastSvg,
  Modal,
  PageTransition,
  ProgressRing,
  Select,
  Skeleton,
  SkeletonCard,
  SplashScreen,
  StaggerGrid,
  StaggerItem,
  Textarea,
  ThemeProvider,
  ThemeToggle,
  ToastProvider,
  useToast,
  VerifiedTranscriptSvg,
} from '../index';

beforeEach(() => {
  window.localStorage.clear();
  document.documentElement.classList.remove('dark');
  document.documentElement.removeAttribute('data-theme');
});

afterEach(() => {
  cleanup();
});

const ToastTrigger: React.FC = () => {
  const { toast } = useToast();
  return (
    <Button
      onClick={() =>
        toast({
          title: 'Skill verified',
          description: 'Added +25 Campus Credits to your wallet.',
          tone: 'success',
          durationMs: 0,
        })
      }
    >
      Show Toast
    </Button>
  );
};

describe('ui design system components', () => {
  it('renders accessible Input with validation error and mono PRN styling', () => {
    render(<Input label="PRN Number" mono error="PRN is required" />);
    const input = screen.getByLabelText('PRN Number');
    expect(input).toHaveAttribute('aria-invalid', 'true');
    expect(input.className).toContain('font-mono');
    expect(screen.getByRole('alert')).toHaveTextContent('PRN is required');
  });

  it('triggers Button onClick when enabled and shows loading state', () => {
    const onClick = vi.fn();
    const { rerender } = render(<Button onClick={onClick}>Submit</Button>);
    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    expect(onClick).toHaveBeenCalledTimes(1);

    rerender(<Button loading>Submit</Button>);
    expect(screen.getByRole('button')).toBeDisabled();
    expect(screen.getByRole('button')).toHaveTextContent('Please wait...');
  });

  it('renders Alert, Badge, Card, Select, and Textarea variants', () => {
    render(
      <Card title="Campus Credits" subtitle="Winter Dusk" variant="champagne">
        <Alert tone="error" title="Error">
          Wrong portal
        </Alert>
        <Badge tone="terracotta">Featured</Badge>
        <Select label="Department" options={[{ value: 'CS', label: 'Computer Science' }]} />
        <Textarea label="Notes" placeholder="Share expectations" />
      </Card>,
    );

    expect(screen.getByText('Campus Credits')).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('Wrong portal');
    expect(screen.getByText('Featured')).toBeInTheDocument();
    expect(screen.getByLabelText('Department')).toBeInTheDocument();
    expect(screen.getByLabelText('Notes')).toBeInTheDocument();
  });

  it('renders Modal when open and invokes onClose on Escape or button click', () => {
    const onClose = vi.fn();
    render(
      <Modal open title="Confirm Request" description="Verify slot timing" onClose={onClose}>
        <p>Monday 18:00 IST</p>
      </Modal>,
    );

    expect(screen.getByRole('dialog', { name: 'Confirm Request' })).toBeInTheDocument();
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByLabelText('Close modal'));
    expect(onClose).toHaveBeenCalledTimes(2);
  });

  it('toggles Light and Dark Winter Dusk themes via ThemeProvider and ThemeToggle', () => {
    render(
      <ThemeProvider>
        <ThemeToggle showLabel />
      </ThemeProvider>,
    );

    const toggle = screen.getByRole('button', { name: 'Switch to dark theme' });
    expect(toggle).toHaveAttribute('aria-pressed', 'false');
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');

    fireEvent.click(toggle);

    expect(document.documentElement.classList.contains('dark')).toBe(true);
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    expect(window.localStorage.getItem('educhain-theme')).toBe('dark');
    expect(screen.getByRole('button', { name: 'Switch to light theme' })).toHaveAttribute(
      'aria-pressed',
      'true',
    );
  });

  it('shows and dismisses Toast notifications', async () => {
    render(
      <ToastProvider>
        <ToastTrigger />
      </ToastProvider>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Show Toast' }));
    expect(screen.getByRole('status')).toHaveTextContent('Skill verified');
    expect(screen.getByRole('status')).toHaveTextContent('Added +25 Campus Credits');

    fireEvent.click(screen.getByRole('button', { name: 'Dismiss notification' }));
    await waitFor(() => {
      expect(screen.queryByRole('status')).not.toBeInTheDocument();
    });
  });

  it('renders AnimatedCounter and LikeBurstButton interactions', () => {
    const onToggle = vi.fn();
    render(
      <div>
        <AnimatedCounter value={1250} prefix="+" suffix=" Cr" durationMs={0} />
        <LikeBurstButton liked={false} count={42} onToggle={onToggle} />
      </div>,
    );

    expect(screen.getByText('+1,250 Cr')).toBeInTheDocument();
    const likeBtn = screen.getByRole('button', { name: 'Like skill' });
    expect(likeBtn).toHaveAttribute('aria-pressed', 'false');
    fireEvent.click(likeBtn);
    expect(onToggle).toHaveBeenCalledTimes(1);
  });

  it('renders Skeleton loaders and motion primitives safely', () => {
    const { container } = render(
      <PageTransition>
        <AmbientBackdrop variant="frost" />
        <Skeleton className="h-6 w-32" />
        <SkeletonCard />
        <StaggerGrid>
          <StaggerItem>
            <span>Card Item</span>
          </StaggerItem>
        </StaggerGrid>
      </PageTransition>,
    );

    expect(screen.getByText('Card Item')).toBeInTheDocument();
    expect(container.querySelectorAll('.ec-skeleton-shimmer').length).toBeGreaterThan(0);
  });

  it('renders EduChainLogo variants cleanly and skips SplashScreen in jsdom test env', () => {
    const { container } = render(
      <>
        <EduChainLogo showTagline />
        <EduChainLogo compact variant="navy" />
        <SplashScreen portalLabel="Student Portal" />
        <CollaborationHeroSvg />
        <LiveBroadcastSvg />
        <VerifiedTranscriptSvg />
        <ProgressRing value={90} label="Profile" />
        <EmptySearchSvg />
        <EmptyCalendarSvg />
        <EmptyInboxSvg />
        <EmptyState
          variant="search"
          title="No matching skills"
          description="Try resetting marketplace filters."
        />
      </>,
    );

    expect(screen.getByText('Campus Skill Exchange')).toBeInTheDocument();
    expect(screen.getByText('Profile')).toBeInTheDocument();
    expect(screen.getByText('No matching skills')).toBeInTheDocument();
    expect(container.querySelectorAll('svg').length).toBeGreaterThanOrEqual(10);
  });
});
