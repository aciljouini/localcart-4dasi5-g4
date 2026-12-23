import { Component, computed, input } from '@angular/core';

/** Tracés au format 24x24, trait de 2 px (style Lucide). */
const PATHS = {
  dashboard: 'M3 3h7v9H3zM14 3h7v5h-7zM14 12h7v9h-7zM3 16h7v5H3z',
  feed: 'M4 11a9 9 0 0 1 9 9M4 4a16 16 0 0 1 16 16M5 20a1 1 0 1 0 0-2 1 1 0 0 0 0 2',
  store: 'M3 9l1.5-5h15L21 9M4 9v11h16V9M3 9a3 3 0 0 0 6 0 3 3 0 0 0 6 0 3 3 0 0 0 6 0M9 20v-6h6v6',
  box: 'M21 8l-9-5-9 5v8l9 5 9-5zM3 8l9 5 9-5M12 13v8',
  cart: 'M2 3h3l2.7 12.4a1 1 0 0 0 1 .8h9.6a1 1 0 0 0 1-.8L21 7H6M9 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2M18 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2',
  orders: 'M5 2v20l2.5-1.5L10 22l2-1.5 2 1.5 2.5-1.5L19 22V2l-2.5 1.5L14 2l-2 1.5L10 2 7.500 3.500zM9 8h6M9 12h6M9 16h4',
  request: 'M12 20h9M16.500 3.500a2.100 2.100 0 0 1 3 3L7 19l-4 1 1-4z',
  truck: 'M14 17V5H2v12h2M14 9h4l4 4v4h-2M9 17h6M6.500 19.500a2.500 2.500 0 1 0 0-5 2.500 2.500 0 0 0 0 5M17.500 19.500a2.500 2.500 0 1 0 0-5 2.500 2.500 0 0 0 0 5',
  star: 'M12 2.500l2.900 6 6.600.9-4.800 4.600 1.200 6.500L12 17.400l-5.900 3.100 1.200-6.500L2.500 9.400l6.600-.9z',
  shield: 'M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10M9 12l2 2 4-4',
  chat: 'M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z',
  users: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8M22 21v-2a4 4 0 0 0-3-3.900M16 3.100a4 4 0 0 1 0 7.800',
  user: 'M20 21a8 8 0 0 0-16 0M12 12a5 5 0 1 0 0-10 5 5 0 0 0 0 10',
  heart: 'M20.800 5.600a5.500 5.500 0 0 0-7.800 0L12 6.700l-1-1.100a5.500 5.500 0 0 0-7.800 7.800L12 22l8.800-8.600a5.500 5.500 0 0 0 0-7.800',
  share: 'M4 12v8h16v-8M16 6l-4-4-4 4M12 2v13',
  trash: 'M3 6h18M8 6V4h8v2M19 6l-1 15H6L5 6M10 11v6M14 11v6',
  edit: 'M4 20h4L19 9l-4-4L4 16zM13.500 6.500l4 4',
  plus: 'M12 5v14M5 12h14',
  check: 'M20 6L9 17l-5-5',
  x: 'M18 6L6 18M6 6l12 12',
  alert: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20M12 7v6M12 16.500v.5',
  menu: 'M4 6h16M4 12h16M4 18h16',
  login: 'M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4M10 17l5-5-5-5M15 12H3',
  logout: 'M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9',
  image: 'M3 3h18v18H3zM8.500 10a1.500 1.500 0 1 0 0-3 1.500 1.500 0 0 0 0 3M21 15l-5-5L5 21',
  pin: 'M12 22s8-7 8-12a8 8 0 1 0-16 0c0 5 8 12 8 12M12 13a3 3 0 1 0 0-6 3 3 0 0 0 0 6',
  flag: 'M4 22V3h13l-2 5 2 5H4',
  globe: 'M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20M2 12h20M12 2c3 3 4 6 4 10s-1 7-4 10c-3-3-4-6-4-10s1-7 4-10',
  home: 'M3 11l9-8 9 8M5 9.500V21h14V9.500M10 21v-6h4v6',
  back: 'M19 12H5M12 19l-7-7 7-7',
} as const;

export type IconName = keyof typeof PATHS;

@Component({
  selector: 'app-icon',
  host: { class: 'inline-flex shrink-0' },
  template: `
    <svg
      viewBox="0 0 24 24"
      [attr.width]="size()"
      [attr.height]="size()"
      [attr.fill]="filled() ? 'currentColor' : 'none'"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
    >
      <path [attr.d]="path()" />
    </svg>
  `,
})
export class Icon {
  readonly name = input.required<IconName>();
  readonly size = input(18);
  readonly filled = input(false);
  protected readonly path = computed(() => PATHS[this.name()]);
}
