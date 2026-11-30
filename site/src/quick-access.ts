export {};

const navigation = document.querySelector<HTMLElement>('.tab-strip');
const menu = navigation?.querySelector('ul');
const template = navigation?.querySelector('template');

if (navigation && menu && template) {
  const entries = new Map([...template.content.querySelectorAll<HTMLLIElement>('li[data-route]')]
    .map((entry) => [entry.dataset.route!, entry]));
  const current = navigation.dataset.current ?? '';
  const storageKey = `nishi.quick-access:${entries.keys().next().value ?? '/'}`;

  function read(): string[] {
    try {
      const stored: unknown = JSON.parse(localStorage.getItem(storageKey) ?? '[]');
      return Array.isArray(stored)
        ? [...new Set(stored.filter((route): route is string => typeof route === 'string' && entries.has(route)))]
        : [];
    } catch {
      return [];
    }
  }

  let routes = read();
  function save() {
    try {
      localStorage.setItem(storageKey, JSON.stringify(routes));
    } catch {
      // Restricted storage still allows removal during this page visit.
    }
  }

  function render(revealCurrent = false) {
    menu!.replaceChildren(...routes.map((route) => {
      const row = entries.get(route)!.cloneNode(true) as HTMLLIElement;
      if (route === current) row.querySelector('a')?.setAttribute('aria-current', 'page');
      return row;
    }));
    navigation!.hidden = routes.length === 0;
    const active = revealCurrent && menu!.querySelector('[aria-current]')?.parentElement;
    if (active) {
      const start = active.offsetLeft;
      const end = start + active.offsetWidth;
      if (start < navigation!.scrollLeft) navigation!.scrollLeft = start;
      else if (end > navigation!.scrollLeft + navigation!.clientWidth) {
        navigation!.scrollLeft = end - navigation!.clientWidth;
      }
    }
  }

  function visit() {
    if (entries.has(current) && !routes.includes(current)) {
      routes.push(current);
      save();
    }
    render(true);
  }

  menu.addEventListener('click', (event) => {
    if (!(event.target instanceof Element)) return;
    const button = event.target.closest('button');
    const row = button?.closest('li');
    const route = row?.dataset.route;
    if (!route || !row) return;
    routes = routes.filter((entry) => entry !== route);
    save();
    if (row.contains(document.activeElement)) {
      const neighbor = row.nextElementSibling ?? row.previousElementSibling;
      const target = neighbor?.querySelector<HTMLButtonElement>('button') ?? document.querySelector<HTMLElement>('main');
      target?.focus({ preventScroll: true });
    }
    row.remove();
    navigation.hidden = routes.length === 0;
  });

  window.addEventListener('storage', (event) => {
    if (event.key === storageKey || event.key === null) {
      routes = read();
      render();
    }
  });

  window.addEventListener('pageshow', (event) => {
    if (event.persisted) {
      routes = read();
      visit();
    }
  });

  visit();
}
