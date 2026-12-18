import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  EduChainApiError,
  type DeliveryMode,
  type LearningNeedDto,
  type PageMeta,
  type SkillCardDto,
  type SkillCategoryTreeDto,
  type SkillLevel,
} from '@educhain/api-client';
import { useAuth } from '@educhain/auth-lib';
import {
  Alert,
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Select,
  SkeletonCard,
  StaggerGrid,
  StaggerItem,
} from '@educhain/ui';
import { SKILL_LEVEL_OPTIONS } from '@educhain/utils';
import { Flame, Search, ShieldCheck, Sparkles, Star } from 'lucide-react';
import { PortalShell } from '../components/PortalShell';
import { SkillCard } from '../components/SkillCard';
import { useProfile } from '../ProfileContext';

export interface ExploreMarketplacePageProps {
  portalName: string;
  heading?: string;
  subtitle?: string;
}

type MarketplaceListingType = 'OFFER' | 'NEED' | 'ALL';

const MODE_FILTER_OPTIONS = [
  { value: 'ONLINE', label: 'Online (Video)' },
  { value: 'CAMPUS', label: 'On-Campus' },
  { value: 'BOTH', label: 'Hybrid (Online & Campus)' },
];

const RATING_FILTER_OPTIONS = [
  { value: '', label: 'Any Rating' },
  { value: '4', label: '4.0+ ★' },
  { value: '4.5', label: '4.5+ ★' },
  { value: '4.8', label: '4.8+ ★' },
];

export const ExploreMarketplacePage: React.FC<ExploreMarketplacePageProps> = ({
  portalName,
  heading = 'Explore Campus Skills',
  subtitle = 'Discover peer-taught topics, verified senior mentors, and hands-on sessions.',
}) => {
  const { skillApi } = useAuth();
  const { departments } = useProfile();

  const [categories, setCategories] = useState<SkillCategoryTreeDto[]>([]);
  const [trending, setTrending] = useState<SkillCardDto[]>([]);
  const [cards, setCards] = useState<SkillCardDto[]>([]);
  const [needs, setNeeds] = useState<LearningNeedDto[]>([]);
  const [meta, setMeta] = useState<PageMeta>({
    page: 0,
    size: 12,
    totalElements: 0,
    totalPages: 0,
  });

  const [listingType, setListingType] = useState<MarketplaceListingType>('OFFER');
  const [queryInput, setQueryInput] = useState('');
  const [appliedQuery, setAppliedQuery] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [skillId, setSkillId] = useState('');
  const [level, setLevel] = useState('');
  const [mode, setMode] = useState('');
  const [department, setDepartment] = useState('');
  const [minRating, setMinRating] = useState('');
  const [verifiedOnly, setVerifiedOnly] = useState(false);
  const [sort, setSort] = useState<'newest' | 'rating' | 'popular' | 'rate_asc'>('newest');
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    Promise.all([skillApi.getCategories(), skillApi.getTrending(6).catch(() => [])])
      .then(([cats, trend]) => {
        if (active) {
          setCategories(cats);
          setTrending(trend);
        }
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [skillApi]);

  const availableSkills = useMemo(() => {
    const selectedCat = categories.find((c) => String(c.id) === categoryId);
    if (selectedCat) {
      return selectedCat.skills;
    }
    return categories.flatMap((c) => c.skills);
  }, [categories, categoryId]);

  const fetchMarketplace = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const shouldFetchOffers = listingType === 'OFFER' || listingType === 'ALL';
      const shouldFetchNeeds = listingType === 'NEED' || listingType === 'ALL';

      const [offerRes, needsRes] = await Promise.all([
        shouldFetchOffers
          ? skillApi.searchOffers({
              q: appliedQuery.trim() || undefined,
              categoryId: categoryId ? Number(categoryId) : undefined,
              skillId: skillId ? Number(skillId) : undefined,
              level: (level || undefined) as SkillLevel | undefined,
              mode: (mode || undefined) as DeliveryMode | undefined,
              department: department || undefined,
              minRating: minRating ? Number(minRating) : undefined,
              verifiedOnly,
              sort,
              page,
              size: 12,
            })
          : Promise.resolve({
              items: [] as SkillCardDto[],
              meta: { page: 0, size: 12, totalElements: 0, totalPages: 0 },
            }),
        shouldFetchNeeds
          ? skillApi.listNeeds({
              skillId: skillId ? Number(skillId) : undefined,
            })
          : Promise.resolve([] as LearningNeedDto[]),
      ]);

      setCards(offerRes.items);
      setMeta(offerRes.meta);

      const qLower = appliedQuery.trim().toLowerCase();
      setNeeds(
        needsRes.filter((item) => {
          if (level && item.desiredLevel !== level) {
            return false;
          }
          if (qLower) {
            return (
              item.title.toLowerCase().includes(qLower) ||
              item.description.toLowerCase().includes(qLower) ||
              item.skillName.toLowerCase().includes(qLower)
            );
          }
          return true;
        }),
      );
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setLoading(false);
    }
  }, [
    appliedQuery,
    categoryId,
    department,
    level,
    listingType,
    minRating,
    mode,
    page,
    skillApi,
    skillId,
    sort,
    verifiedOnly,
  ]);

  useEffect(() => {
    void fetchMarketplace();
  }, [fetchMarketplace]);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setPage(0);
    setAppliedQuery(queryInput);
  };

  const handleToggleLike = async (card: SkillCardDto) => {
    setBusyId(card.id);
    setError(null);
    const prevLiked = card.likedByMe;
    const prevCount = card.likesCount;
    const optimisticLiked = !prevLiked;
    const optimisticCount = Math.max(0, prevCount + (optimisticLiked ? 1 : -1));

    const applyCounts = (likedByMe: boolean, likesCount: number) => {
      setCards((prev) =>
        prev.map((item) =>
          item.id === card.id ? { ...item, likedByMe, likesCount } : item,
        ),
      );
      setTrending((prev) =>
        prev.map((item) =>
          item.id === card.id ? { ...item, likedByMe, likesCount } : item,
        ),
      );
    };

    applyCounts(optimisticLiked, optimisticCount);
    try {
      const res = prevLiked
        ? await skillApi.unlikeOffer(card.id)
        : await skillApi.likeOffer(card.id);
      applyCounts(optimisticLiked, res.likesCount);
    } catch (err) {
      applyCounts(prevLiked, prevCount);
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusyId(null);
    }
  };

  const handleToggleBookmark = async (card: SkillCardDto) => {
    setBusyId(card.id);
    setError(null);
    try {
      if (card.bookmarkedByMe) {
        await skillApi.removeBookmark(card.id);
      } else {
        await skillApi.bookmarkOffer(card.id);
      }
      const nextSaved = !card.bookmarkedByMe;
      setCards((prev) =>
        prev.map((item) => (item.id === card.id ? { ...item, bookmarkedByMe: nextSaved } : item)),
      );
    } catch (err) {
      setError(EduChainApiError.fromAxiosError(err).message);
    } finally {
      setBusyId(null);
    }
  };

  return (
    <PortalShell portalName={portalName}>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-1">
          <h1 className="font-display text-2xl font-bold tracking-tight text-navy-900 dark:text-white sm:text-3xl">
            {heading}
          </h1>
          <p className="text-sm text-mist-dark dark:text-mist-light">{subtitle}</p>
        </div>
        <Link to="/bounties">
          <Button variant="champagne" size="md">
            <Flame className="h-4 w-4 text-terracotta" aria-hidden="true" />
            Browse Urgent Bounties →
          </Button>
        </Link>
      </div>

      {trending.length > 0 && (
        <Card
          variant="glass"
          title="Trending on Campus"
          subtitle="Popular peer-taught skills across sessions and likes."
          action={<Sparkles className="h-4 w-4 text-terracotta" aria-hidden="true" />}
        >
          <div className="flex flex-wrap gap-2">
            {trending.map((item) => (
              <Link
                key={item.id}
                to={`/skills/${item.id}`}
                className="flex items-center gap-2 rounded-xl border border-mist/30 bg-white/85 px-3 py-2 text-xs shadow-frost-sm transition hover:border-terracotta/50 hover:bg-white dark:border-mist/20 dark:bg-dusk-900/85"
              >
                <span className="font-semibold text-navy-900 dark:text-white">{item.title}</span>
                <Badge tone="brand">{item.skillName}</Badge>
                <span className="inline-flex items-center gap-0.5 font-mono text-mist-dark dark:text-champagne">
                  <Star className="h-3 w-3 fill-terracotta text-terracotta" aria-hidden="true" />
                  {item.avgRating}
                </span>
              </Link>
            ))}
          </div>
        </Card>
      )}

      {/* Frosted Multi-Filter Bar */}
      <Card variant="glass">
        <form onSubmit={handleSearchSubmit} className="space-y-4">
          <div className="flex flex-col gap-3 lg:flex-row lg:items-end">
            <div className="flex-1">
              <Input
                label="Search Skills"
                placeholder="Search Java, React, DBMS, system design..."
                value={queryInput}
                onChange={(e) => setQueryInput(e.target.value)}
              />
            </div>

            {/* Listing Type Switcher */}
            <div className="space-y-1.5">
              <span className="block text-sm font-medium text-navy-700 dark:text-frost">
                Listing Type
              </span>
              <div
                role="group"
                aria-label="Listing type filter"
                className="inline-flex rounded-xl border border-mist/35 bg-white/85 p-1 dark:bg-dusk-900/85"
              >
                {(
                  [
                    { id: 'OFFER', label: 'Offer' },
                    { id: 'NEED', label: 'Need' },
                    { id: 'ALL', label: 'All' },
                  ] as const
                ).map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    aria-pressed={listingType === item.id}
                    onClick={() => {
                      setListingType(item.id);
                      setPage(0);
                    }}
                    className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                      listingType === item.id
                        ? 'bg-navy-600 text-white shadow-frost-sm'
                        : 'text-navy-700 hover:bg-frost/55 dark:text-frost dark:hover:bg-navy-800'
                    }`}
                  >
                    {item.label}
                  </button>
                ))}
              </div>
            </div>

            <Button type="submit">
              <Search className="h-4 w-4" aria-hidden="true" />
              Search
            </Button>
          </div>

          {/* Clickable Category Filter Chips */}
          {categories.length > 0 && (
            <div className="flex flex-wrap items-center gap-1.5" aria-label="Category filter chips">
              <button
                type="button"
                aria-pressed={categoryId === ''}
                onClick={() => {
                  setCategoryId('');
                  setSkillId('');
                  setPage(0);
                }}
                className={`rounded-full border px-3 py-1 text-xs font-medium transition ${
                  categoryId === ''
                    ? 'border-terracotta bg-terracotta text-white shadow-frost-sm'
                    : 'border-mist/35 bg-white/75 text-navy-700 hover:bg-frost/60 dark:bg-dusk-900/75 dark:text-frost'
                }`}
              >
                All Categories
              </button>
              {categories.map((cat) => {
                const selected = categoryId === String(cat.id);
                return (
                  <button
                    key={cat.id}
                    type="button"
                    aria-pressed={selected}
                    onClick={() => {
                      setCategoryId(selected ? '' : String(cat.id));
                      setSkillId('');
                      setPage(0);
                    }}
                    className={`rounded-full border px-3 py-1 text-xs font-medium transition ${
                      selected
                        ? 'border-terracotta bg-terracotta text-white shadow-frost-sm'
                        : 'border-mist/35 bg-white/75 text-navy-700 hover:bg-frost/60 dark:bg-dusk-900/75 dark:text-frost'
                    }`}
                  >
                    {cat.name}
                  </button>
                );
              })}
            </div>
          )}

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-6">
            <Select
              label="Skill"
              placeholder="All Skills"
              value={skillId}
              onChange={(e) => {
                setSkillId(e.target.value);
                setPage(0);
              }}
              options={availableSkills.map((s) => ({ value: s.id, label: s.name }))}
            />
            <Select
              label="Level"
              placeholder="Any Level"
              value={level}
              onChange={(e) => {
                setLevel(e.target.value);
                setPage(0);
              }}
              options={SKILL_LEVEL_OPTIONS.map((o) => ({ value: o.value, label: o.value }))}
            />
            <Select
              label="Mode"
              placeholder="Any Mode"
              value={mode}
              onChange={(e) => {
                setMode(e.target.value);
                setPage(0);
              }}
              options={MODE_FILTER_OPTIONS}
            />
            <Select
              label="Department"
              placeholder="All Depts"
              value={department}
              onChange={(e) => {
                setDepartment(e.target.value);
                setPage(0);
              }}
              options={departments.map((d) => ({ value: d.code, label: `${d.code} – ${d.name}` }))}
            />
            <Select
              label="Minimum Rating"
              value={minRating}
              onChange={(e) => {
                setMinRating(e.target.value);
                setPage(0);
              }}
              options={RATING_FILTER_OPTIONS}
            />
            <Select
              label="Sort By"
              value={sort}
              onChange={(e) => {
                setSort(e.target.value as typeof sort);
                setPage(0);
              }}
              options={[
                { value: 'newest', label: 'Newest' },
                { value: 'rating', label: 'Top Rated' },
                { value: 'popular', label: 'Most Sessions' },
                { value: 'rate_asc', label: 'Lowest Credits/hr' },
              ]}
            />
          </div>

          <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-mist/30 bg-white/75 px-3 py-2 text-sm font-medium text-navy-800 dark:bg-dusk-900/75 dark:text-frost">
            <input
              type="checkbox"
              checked={verifiedOnly}
              onChange={(e) => {
                setVerifiedOnly(e.target.checked);
                setPage(0);
              }}
              className="h-4 w-4 rounded border-mist/50 text-terracotta focus:ring-terracotta"
            />
            <ShieldCheck className="h-4 w-4 text-terracotta" aria-hidden="true" />
            <span>Show mentor-verified skills only</span>
          </label>
        </form>
      </Card>

      {error && <Alert tone="error">{error}</Alert>}

      {loading ? (
        <div
          aria-busy="true"
          aria-label="Loading marketplace"
          className="grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-3"
        >
          {Array.from({ length: 6 }).map((_, idx) => (
            <SkeletonCard key={idx} />
          ))}
        </div>
      ) : (
        <>
          {(listingType === 'OFFER' || listingType === 'ALL') && (
            <section className="space-y-4">
              {cards.length === 0 ? (
                <Card>
                  <EmptyState
                    variant="search"
                    title="No matching skill offerings found"
                    description="Try clearing your filters, broadening your search query, or posting an Urgent Bounty."
                    action={
                      <Link to="/bounties">
                        <Button variant="primary" size="sm">
                          Post an Urgent Bounty
                        </Button>
                      </Link>
                    }
                  />
                </Card>
              ) : (
                <>
                  <StaggerGrid className="grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-3">
                    {cards.map((card) => (
                      <StaggerItem key={card.id}>
                        <SkillCard
                          card={card}
                          busy={busyId === card.id}
                          onToggleLike={handleToggleLike}
                          onToggleBookmark={handleToggleBookmark}
                        />
                      </StaggerItem>
                    ))}
                  </StaggerGrid>

                  <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-mist/25 bg-white/85 px-5 py-3 text-sm dark:border-mist/20 dark:bg-dusk-900/85">
                    <span className="font-mono text-xs text-mist-dark dark:text-mist-light">
                      Showing page {meta.page + 1} of {Math.max(1, meta.totalPages)} (
                      {meta.totalElements} total)
                    </span>
                    <div className="flex gap-2">
                      <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        disabled={meta.page <= 0}
                        onClick={() => setPage((p) => Math.max(0, p - 1))}
                      >
                        Previous
                      </Button>
                      <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        disabled={meta.page + 1 >= meta.totalPages}
                        onClick={() => setPage((p) => p + 1)}
                      >
                        Next
                      </Button>
                    </div>
                  </div>
                </>
              )}
            </section>
          )}

          {(listingType === 'NEED' || listingType === 'ALL') && (
            <section aria-label="Student Learning Needs" className="space-y-4">
              <div className="flex items-center justify-between">
                <h2 className="font-display text-lg font-bold text-navy-900 dark:text-white">
                  Open Student Needs & Bounties ({needs.length})
                </h2>
                <Link
                  to="/bounties"
                  className="text-xs font-semibold text-terracotta-700 hover:underline dark:text-champagne"
                >
                  Open Bounty Board →
                </Link>
              </div>
              {needs.length === 0 ? (
                <Card>
                  <EmptyState
                    variant="inbox"
                    title="No open student needs match your filters"
                    description="Check back soon or browse active peer teaching offers."
                  />
                </Card>
              ) : (
                <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
                  {needs.map((need) => (
                    <Card
                      key={need.id}
                      variant={need.bountyStatus === 'OPEN' || need.urgency === 'HIGH' ? 'champagne' : 'default'}
                      hoverable
                    >
                      <div className="space-y-2.5">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <Badge tone="brand">{need.skillName}</Badge>
                            <Badge tone="terracotta">{need.urgency} URGENCY</Badge>
                            {need.bountyStatus !== 'NONE' && (
                              <Badge tone="success">BOUNTY: {need.bountyStatus}</Badge>
                            )}
                          </div>
                          <span className="font-mono text-xs font-semibold text-navy-900 dark:text-champagne">
                            {need.budgetCredits} credits
                          </span>
                        </div>
                        <h3 className="font-display text-base font-bold text-navy-900 dark:text-white">
                          {need.title}
                        </h3>
                        <p className="text-sm text-mist-dark dark:text-mist-light">
                          {need.description}
                        </p>
                        <div className="flex items-center justify-between pt-2">
                          <Link
                            to={`/u/${need.ownerId}`}
                            className="text-xs font-medium text-navy-700 hover:underline dark:text-frost"
                          >
                            Posted by {need.ownerName}
                          </Link>
                          <Link to="/bounties">
                            <Button variant="primary" size="sm">
                              Offer Help
                            </Button>
                          </Link>
                        </div>
                      </div>
                    </Card>
                  ))}
                </div>
              )}
            </section>
          )}
        </>
      )}
    </PortalShell>
  );
};
