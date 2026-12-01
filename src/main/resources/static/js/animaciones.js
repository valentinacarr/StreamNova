/* Animaciones de StreamNova (solo presentación; nada de lógica de negocio) */
document.addEventListener('DOMContentLoaded', () => {
  const sinMovimiento = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  // 1. Barra que se vuelve de vidrio al hacer scroll
  const barra = document.querySelector('.barra');
  const onScroll = () => barra && barra.classList.toggle('scroll', window.scrollY > 10);
  window.addEventListener('scroll', onScroll); onScroll();

  // 2. Revelar tarjetas al entrar en pantalla (la clase se pone con JS: sin JS todo se ve igual)
  if (!sinMovimiento && 'IntersectionObserver' in window) {
    const io = new IntersectionObserver((entradas) => {
      entradas.forEach(e => { if (e.isIntersecting) { e.target.classList.add('visible'); io.unobserve(e.target); } });
    }, { threshold: .12 });
    document.querySelectorAll('.sn-card, .revelar').forEach((el, i) => {
      el.classList.add('revelar');
      el.style.transitionDelay = (i % 3) * 0.12 + 's';
      io.observe(el);
    });
  }

  // 3. Contadores animados
  document.querySelectorAll('[data-contar]').forEach(el => {
    const meta = parseInt(el.dataset.contar || '0', 10);
    if (sinMovimiento) { el.textContent = meta; return; }
    const io = new IntersectionObserver((es) => es.forEach(e => {
      if (!e.isIntersecting) return;
      io.unobserve(el);
      const t0 = performance.now(), dur = 1400;
      const paso = (t) => {
        const p = Math.min((t - t0) / dur, 1);
        el.textContent = Math.round(meta * (1 - Math.pow(1 - p, 3)));
        if (p < 1) requestAnimationFrame(paso);
      };
      requestAnimationFrame(paso);
    }));
    io.observe(el);
  });

  // 4. Inclinación 3D de las tarjetas
  if (!sinMovimiento) {
    document.querySelectorAll('.sn-card, [data-tilt]').forEach(card => {
      card.addEventListener('mousemove', (e) => {
        const r = card.getBoundingClientRect();
        const x = (e.clientX - r.left) / r.width - .5;
        const y = (e.clientY - r.top) / r.height - .5;
        card.style.transform = `perspective(900px) rotateY(${x * 7}deg) rotateX(${-y * 7}deg) translateY(-4px)`;
      });
      card.addEventListener('mouseleave', () => { card.style.transform = ''; });
    });
  }

  // 5. Luz que sigue al mouse
  const luz = document.querySelector('.brillo-mouse');
  if (luz && !sinMovimiento) window.addEventListener('mousemove', (e) => { luz.style.left = e.clientX + 'px'; luz.style.top = e.clientY + 'px'; });

  // 6. Marquesina infinita (duplica el contenido)
  document.querySelectorAll('.pista').forEach(p => { p.innerHTML += p.innerHTML; });

  // 7. Efecto onda en los botones
  document.querySelectorAll('.btn-nube, .btn-g, .btn-primary, .btn-warning').forEach(b => b.addEventListener('click', (e) => {
    const r = b.getBoundingClientRect(), s = Math.max(r.width, r.height);
    const o = document.createElement('span');
    o.className = 'ripple';
    o.style.cssText = `width:${s}px;height:${s}px;left:${e.clientX - r.left - s / 2}px;top:${e.clientY - r.top - s / 2}px`;
    b.appendChild(o); setTimeout(() => o.remove(), 600);
  }));

  // 8. Marcar el enlace de la página actual en la barra
  document.querySelectorAll('.barra .ico-nav[href]').forEach(a => {
    const ruta = new URL(a.href).pathname;
    if (ruta !== '/' && location.pathname.startsWith(ruta)) a.classList.add('activo');
  });

  // 9. Quitar el aviso flotante al terminar su animación
  document.querySelectorAll('.aviso').forEach(a => setTimeout(() => a.remove(), 5200));
});
