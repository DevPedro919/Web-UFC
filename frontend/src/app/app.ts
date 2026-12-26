import { Component, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { ModuleRegistryService } from './core/services/module-registry.service';
import { ModuleNavItem } from './core/models/module-nav-item.model';
import { I18nService } from './core/services/i18n.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './core/layout/app-shell.component.html',
  styleUrl: './core/layout/app-shell.component.scss'
})
export class App {
  readonly collapsed = signal(false);
  readonly pageTitle = signal('Início');
  readonly theme = signal<'dark' | 'light'>(this.getInitialTheme());
  readonly modules: ModuleNavItem[];

  constructor(private registry: ModuleRegistryService, private router: Router, public i18n: I18nService) {
    this.modules = this.registry.getModules();
    this.applyTheme(this.theme());
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd)).subscribe(() => {
      const current = this.modules.find((m) => this.router.url.startsWith(m.path));
      this.pageTitle.set(current ? this.i18n.navName(current.id, current.name) : 'UFC Analytics');
    });
  }

  toggleLang(): void {
    this.i18n.toggle();
    const current = this.modules.find((m) => this.router.url.startsWith(m.path));
    if (current) this.pageTitle.set(this.i18n.navName(current.id, current.name));
  }

  toggleSidebar(): void { this.collapsed.update((v) => !v); }

  toggleTheme(): void {
    const next = this.theme() === 'dark' ? 'light' : 'dark';
    this.theme.set(next);
    localStorage.setItem('ua-theme', next);
    this.applyTheme(next);
  }

  private getInitialTheme(): 'dark' | 'light' {
    const saved = localStorage.getItem('ua-theme');
    return saved === 'light' ? 'light' : 'dark';
  }

  private applyTheme(theme: 'dark' | 'light'): void {
    document.documentElement.setAttribute('data-theme', theme);
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', theme === 'dark' ? '#0b0c0f' : '#f4f5f7');
  }

  iconFor(icon: string): string {
    const icons: Record<string, string> = {
      home: 'M3 10.5 12 3l9 7.5V21a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1v-10.5Z',
      cards: 'M4 5a2 2 0 0 1 2-2h7a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5Zm4 1v2h5V6H8Zm8-1h2a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2v-1h2v1h9V7h-2V5Z',
      trophy: 'M7 4h10v3a5 5 0 0 1-4 4.9V15h3v2H8v-2h3v-3.1A5 5 0 0 1 7 7V4ZM4 5h2v3a3 3 0 0 1-2-2.8V5Zm14 0h2v.2A3 3 0 0 1 18 8V5Z',
      api: 'M4 7a3 3 0 0 1 3-3h10a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3V7Zm4 2h2v6H8V9Zm4 2h2v4h-2v-4Zm4-3h-2v7h2V8Z',
      history: 'M12 6a1 1 0 0 1 1 1v4.59l2.7 2.7a1 1 0 1 1-1.4 1.42l-3-3A1 1 0 0 1 11 12V7a1 1 0 0 1 1-1Zm0-4a10 10 0 1 0 9.95 11h-2.02A8 8 0 1 1 12 4c1.85 0 3.55.63 4.9 1.69V4h2v5h-5V7h1.74A7.96 7.96 0 0 0 12 2Z',
      next: 'M7 2a1 1 0 0 1 1 1v1h8V3a1 1 0 1 1 2 0v1h1a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h1V3a1 1 0 0 1 1-1Zm12 8H5v9h14v-9ZM6 6H5v2h14V6h-1v1h-2V6H8v1H6V6Zm7 5 3 3-3 3v-2H9v-2h4v-2Z',
      star: 'M12 2l2.9 6.26 6.6.57-5 4.36 1.5 6.45L12 16.9 5.99 19.64l1.5-6.45-5-4.36 6.6-.57L12 2Z',
      target: 'M12 2a10 10 0 1 0 10 10A10.01 10.01 0 0 0 12 2Zm0 2a8 8 0 1 1-8 8 8 8 0 0 1 8-8Zm0 3a5 5 0 1 0 5 5 5 5 0 0 0-5-5Zm0 2a3 3 0 1 1-3 3 3 3 0 0 1 3-3Zm0 2a1 1 0 1 0 1 1 1 1 0 0 0-1-1Z'
    };
    return icons[icon] ?? icons['cards'];
  }
}

