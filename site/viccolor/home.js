(() => {
  'use strict';

  const cover = document.getElementById('premiere');
  const reel = cover.querySelector('.showreel');
  const stage = reel.querySelector('.scenery');
  const tabs = [...reel.querySelectorAll('[data-scene]')];
  const caption = reel.querySelector('.scene-caption');
  const work = document.getElementById('scene-work');
  const toggle = document.getElementById('scene-toggle');
  const motion = matchMedia('(prefers-reduced-motion: reduce)');
  const dataSaver = navigator.connection?.saveData;
  const catalog = new Map(window.VicColorWorks.map(item => [item.id, item]));
  const scenes = tabs.map(tab => catalog.get(tab.dataset.scene));
  const first = stage.querySelector('img');
  const interval = 8000;
  let index = 0, selected = 0, elapsed = 0, lastFrame = 0, clock = 0;
  let paused = Boolean(motion.matches || dataSaver), visible = false, loading = false;

  // Draw the two translucent layers once per resize. Only CSS transforms
  // run while the cover is on screen, without repainting thousands of dots.
  function paint(canvas, back) {
    const w = canvas.clientWidth, h = canvas.clientHeight;
    const ctx = canvas.getContext('2d');
    if (!ctx || !w || !h) return;
    const dpr = Math.min(devicePixelRatio || 1, 2);
    canvas.width = Math.round(w * dpr);
    canvas.height = Math.round(h * dpr);
    ctx.scale(dpr, dpr);
    let seed = back ? 5803 : 9029;
    const random = () => (seed = seed * 16807 % 2147483647) / 2147483647;
    const colors = ['#fa6799','#e6447c','#ff96a3','#eb87a1','#ae59a4','#ffb295'];
    const total = Math.min(5800, w * (back ? 4.4 : 5));
    const size = Math.min(1.4, Math.max(.63, w / 960));
    for (let k = 0; k < total; k++) {
      const x = random();
      const wave = Math.sin(7.7 * x - .33) * .084 + Math.sin(12 * x + 2.9) * .048;
      const spread = (random() + random() + random() - 1.5);
      const y = .53 + (back ? -wave * .82 : wave) + spread * (k % 4 ? .18 : .54);
      const r = random();
      ctx.beginPath();
      ctx.fillStyle = colors[k % colors.length];
      ctx.globalAlpha = (back ? .38 : .67) * (.2 + random() * .8) * Math.min(1, Math.max(0, y * 3.4));
      ctx.arc(x * w, y * h, (.5 + r ** 4 * 2.75) * size, 0, Math.PI * 2);
      ctx.fill();
    }
  }
  const layers = [...cover.querySelectorAll('.tide')];
  function drawRibbon() { layers.forEach(paint); }
  if ('ResizeObserver' in window) new ResizeObserver(drawRibbon).observe(layers[0]);
  else {
    drawRibbon();
    window.addEventListener('resize', drawRibbon);
  }

  // Keep an already decoded image visible if the next scene is slow or missing.
  const images = [first];
  function load(i) {
    if (!images[i]) {
      const pic = new Image();
      const base = 'media/home/' + scenes[i].id;
      pic.alt = scenes[i].name + '，' + scenes[i].brief;
      pic.className = 'landscape';
      pic.sizes = first.sizes;
      pic.srcset = base + '-sm.webp 1280w, ' + base + '.webp 2400w';
      pic.src = base + '.webp';
      images[i] = pic;
    }
    return images[i];
  }
  function showProgress() {
    tabs[index].style.setProperty('--elapsed', paused ? 1 : Math.max(.06, elapsed / interval));
  }
  async function choose(target) {
    const i = (target + tabs.length) % tabs.length;
    selected = i;
    loading = true;
    const pic = load(i);
    try {
      await pic.decode();
    } catch {
      if (i !== selected) return;
      if (!pic.naturalWidth) {
        // Local copies of the gallery also contain all 50 smaller stills.
        pic.removeAttribute('srcset');
        pic.src = 'works/' + scenes[i].id + '.jpg';
        try { await pic.decode(); } catch {
          if (i === selected) {
            loading = false;
            elapsed = 0;
            setPaused(true);
          }
          return;
        }
      }
    }
    if (i !== selected) return;
    if (i !== index) {
      const previous = images[index];
      stage.querySelector('.departing')?.remove();
      previous.className = 'landscape departing';
      previous.setAttribute('aria-hidden', 'true');
      pic.className = 'landscape';
      pic.removeAttribute('aria-hidden');
      stage.append(pic);
      // Commit the transparent starting state before fading in above the old scene.
      void pic.offsetWidth;
      pic.classList.add('current');
      tabs[index].removeAttribute('aria-current');
      tabs[index].style.removeProperty('--elapsed');
      index = i;
      tabs[index].setAttribute('aria-current', 'true');
      caption.querySelector('b').textContent = String(index + 1).padStart(2, '0');
      work.href = '#work-' + scenes[index].id;
      work.querySelector('span').textContent = scenes[index].name;
    }
    elapsed = 0;
    loading = false;
    showProgress();
    schedule();
  }
  function tick(now) {
    clock = 0;
    if (lastFrame) elapsed += now - lastFrame;
    lastFrame = now;
    showProgress();
    if (elapsed >= interval) choose(index + 1);
    else {
      if (elapsed > interval * .68 && !dataSaver) load((index + 1) % tabs.length);
      clock = requestAnimationFrame(tick);
    }
  }
  function schedule() {
    const play = visible && !paused && !document.hidden && !document.querySelector('dialog[open]');
    cover.classList.toggle('still', !play);
    cancelAnimationFrame(clock);
    lastFrame = 0;
    if (play && !loading) clock = requestAnimationFrame(tick);
  }
  function setPaused(value) {
    paused = value;
    toggle.setAttribute('aria-label', paused ? '开始轮播' : '暂停轮播');
    toggle.querySelector('use').setAttribute('href', paused ? '#i-play' : '#i-pause');
    caption.setAttribute('aria-live', paused ? 'polite' : 'off');
    showProgress();
    schedule();
  }
  function select(target) {
    setPaused(true);
    choose(target);
  }
  toggle.onclick = () => setPaused(!paused);
  document.getElementById('scene-prev').onclick = () => select(selected - 1);
  document.getElementById('scene-next').onclick = () => select(selected + 1);
  tabs.forEach((tab, i) => { tab.onclick = () => select(i); });
  reel.onkeydown = e => {
    if (e.altKey || e.ctrlKey || e.metaKey || !['ArrowLeft','ArrowRight'].includes(e.key)) return;
    e.preventDefault();
    select(selected + (e.key === 'ArrowLeft' ? -1 : 1));
    if (tabs.includes(e.target)) tabs[selected].focus({ preventScroll:true });
  };
  reel.addEventListener('focusin', e => {
    if (e.target.matches(':focus-visible') && !reel.contains(e.relatedTarget)) setPaused(true);
  });
  let origin;
  reel.addEventListener('touchstart', e => {
    origin = e.touches.length === 1 && !e.target.closest('button,a') ? e.touches[0] : null;
  }, { passive:true });
  reel.addEventListener('touchend', e => {
    if (!origin) return;
    const dx = e.changedTouches[0].clientX - origin.clientX;
    const dy = e.changedTouches[0].clientY - origin.clientY;
    origin = null;
    if (Math.abs(dx) > Math.max(42, Math.abs(dy) * 1.6)) select(selected + (dx < 0 ? 1 : -1));
  }, { passive:true });
  reel.addEventListener('touchcancel', () => { origin = null; });
  motion.addEventListener('change', () => { if (motion.matches) setPaused(true); });
  document.addEventListener('visibilitychange', schedule);
  const dialogs = new MutationObserver(schedule);
  document.querySelectorAll('dialog').forEach(dialog => dialogs.observe(dialog, { attributeFilter:['open'] }));
  if ('IntersectionObserver' in window) {
    new IntersectionObserver(([entry]) => {
      // The sticky header can hide a strip which the viewport still counts.
      visible = entry.intersectionRatio >= .2;
      schedule();
    }, { threshold:.2 }).observe(cover);
  } else visible = true;
  reel.querySelector('.scene-controls').hidden = false;
  reel.querySelector('.scene-options').hidden = false;
  setPaused(paused);
})();
