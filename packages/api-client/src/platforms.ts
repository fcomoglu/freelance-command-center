import type { components } from './schema';

/** A platform's code, as the API names it. */
export type Platform = components['schemas']['Job']['platform'];

// Keyed by every platform, so the type check fails until a platform the API adds is listed here.
const listed = {
  freelancer: true,
  upwork: true,
  fiverr: true,
  bionluk: true,
  arc_dev: true,
} satisfies Record<Platform, true>;

/** Every platform, in the order the clients list them. */
export const platforms = Object.keys(listed) as readonly Platform[];
