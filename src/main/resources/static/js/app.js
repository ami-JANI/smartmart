/* Page effects for every page (layout/base.html). Plain JavaScript, no libraries.
   - The top bar gets a shadow once the page scrolls.
   - Cards, tiles and tables below the first screen fade up as they scroll into view.
   Smooth scrolling itself is CSS (scroll-behavior in app.css). Nothing here runs when the
   device asks for reduced motion, and every page works without this file: content is only
   hidden after this script has set up the observer that shows it again. */
(function () {
    'use strict';

    var topbar = document.querySelector('.topbar');
    if (topbar) {
        var onScroll = function () { topbar.classList.toggle('is-scrolled', window.scrollY > 4); };
        window.addEventListener('scroll', onScroll, { passive: true });
        onScroll();
    }

    var reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (reduced || !('IntersectionObserver' in window)) { return; }

    var selector = [
        '.stat-tile', '.home-card', '.dash-grid > .card', '.table-wrap', '.card:not(.summary)',
        '.details > div', '.po-meta', '.toolbar'
    ].join(',');
    var targets = Array.prototype.filter.call(document.querySelectorAll('main ' + selector), function (el) {
        // Only what starts below the first screen; what is already visible stays as it is.
        // Nested matches (a card inside a card) are skipped so a block moves only once.
        return el.getBoundingClientRect().top > window.innerHeight && !el.parentElement.closest(selector);
    });
    if (!targets.length) { return; }

    var observer = new IntersectionObserver(function (entries) {
        entries.forEach(function (entry) {
            if (!entry.isIntersecting) { return; }
            entry.target.classList.add('is-visible');
            observer.unobserve(entry.target);
        });
    }, { rootMargin: '0px 0px -8% 0px', threshold: 0.08 });

    targets.forEach(function (el) {
        // Siblings that arrive together come in one after another, at most 4 steps apart.
        var index = Array.prototype.indexOf.call(el.parentElement.children, el) % 4;
        el.style.setProperty('--reveal-delay', (index * 70) + 'ms');
        el.classList.add('reveal');
        observer.observe(el);
    });
}());
