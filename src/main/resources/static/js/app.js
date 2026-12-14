(function () {
    'use strict';

    function storage() {
        try { return typeof window !== 'undefined' ? window.localStorage : null; } catch (error) { return null; }
    }

    function applyTheme(theme) {
        const selected = theme === 'light' || theme === 'dark' ? theme : 'light';
        document.documentElement.dataset.theme = selected;
        const store = storage();
        if (store) store.setItem('amateur-theme', selected);
        document.querySelectorAll('[data-theme-toggle]').forEach((button) => {
            button.setAttribute('aria-label', selected === 'dark' ? 'Switch to light mode' : 'Switch to dark mode');
            button.innerHTML = selected === 'dark' ? '<i class="fa-solid fa-sun"></i>' : '<i class="fa-solid fa-moon"></i>';
        });
    }

    function addPreferences() {
        if (document.querySelector('.app-preferences')) return;
        const bar = document.createElement('div');
        bar.className = 'app-preferences';
        bar.innerHTML = '<a href="?lang=en" data-lang="en">EN</a><a href="?lang=sw" data-lang="sw">SW</a>' +
            '<button type="button" data-theme-toggle title="Toggle theme"></button>';
        document.body.appendChild(bar);
        const store = storage();
        const active = new URLSearchParams(window.location.search).get('lang') || (store ? store.getItem('amateur-lang') : null) || 'en';
        bar.querySelectorAll('[data-lang]').forEach((link) => {
            if (link.dataset.lang === active) link.classList.add('active');
            link.addEventListener('click', () => { const current = storage(); if (current) current.setItem('amateur-lang', link.dataset.lang); });
        });
        bar.querySelector('[data-theme-toggle]').addEventListener('click', () => {
            applyTheme(document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark');
        });
    }

    window.addEventListener('DOMContentLoaded', () => {
        const store = storage();
        applyTheme(store ? (store.getItem('amateur-theme') || 'light') : 'light');
        addPreferences();
        document.querySelectorAll('[data-theme-toggle]').forEach((button) => {
            button.addEventListener('click', () => applyTheme(document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark'));
        });
    });
})();
