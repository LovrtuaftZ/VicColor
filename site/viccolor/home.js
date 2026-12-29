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
  let index = 0, selected = 0, revision = 0, preloadTimer, timer, fade;
  let paused = Boolean(motion.matches || dataSaver), visible = false;

  // Each ribbon is a single, transparent bitmap. Its fine trails and points
  // are drawn only on resize. The compositor moves both layers independently.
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
    const colors = ['#e74c8d','#da4571','#f69b9e','#eb87a1','#b56199','#fcad85'];
    const size = Math.min(1.5, Math.max(.62, w / 1050));
    const total = Math.min(4200, w * (back ? 2.4 : 3.5));
    const height = (x, t) => .6 + Math.sin(7.3*x + .4) * .145 + Math.cos(14*x - .6) * .07
      + (back ? -.16 : .12) * Math.sin(9*x - 1.55) + t * (.14 + .12*Math.sin(x*12 + .6));
    ctx.strokeStyle = back ? '#e0ad75' : '#f26699';
    for (let k = 0; k < 14; k++) {
      const t = (k - 6) / 8;
      ctx.lineWidth = k === 4 ? 1 : .5;
      ctx.globalAlpha = k === 4 ? .42 : .14;
      ctx.beginPath();
      for (let j = 0; j <= 250; j++) ctx.lineTo(w*j/250, h*height(j/250,t));
      ctx.stroke();
    }
    for (let k = 0; k < total; k++) {
      const x = random(), scatter = random() + random() + random() - 1.5;
      const y = height(x, (random() - .5)*1.45) + scatter * (k % 4 ? .11 : .55);
      const radius = (.38 + random() ** 5 * 1.95) * size;
      ctx.fillStyle = colors[k % colors.length];
      ctx.globalAlpha = (back ? .43 : .72) * (.24 + random() * .76) * Math.min(1, Math.max(0, y*3));
      ctx.beginPath();
      if (k % 131 === 0) {
        const s = radius * 3.5 + 1;
        ctx.save();
        ctx.translate(x*w,y*h);
        ctx.moveTo(0,-s);
        for (let q=0;q<4;q++) { ctx.quadraticCurveTo(0,0,s,0); ctx.rotate(Math.PI/2); }
        ctx.restore();
      } else ctx.arc(x*w,y*h,radius,0,Math.PI*2);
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
  const bars = tabs.map(button => button.appendChild(document.createElement('i')));
  // One transform animation is both the clock and the progress indicator.
  // No per-frame layout reads, JS timers for rendering or forced reflows.
  function schedule() {
    const play = visible && !paused && !document.hidden && !document.querySelector('dialog[open]');
    cover.classList.toggle('still', !play);
    clearTimeout(preloadTimer);
    if (!play) {
      if (timer?.playState === 'finished') {
        // The clock can finish while the next photo is still decoding.
        // A pause must also invalidate that pending automatic change.
        revision++;
        selected = index;
        clearClock();
      } else if (timer?.playState === 'running') timer.pause();
      return;
    }
    if (!timer) {
      timer = bars[index].animate([{transform:'scaleX(.04)'}, {transform:'scaleX(1)'}],
        {duration:interval, fill:'both'});
      timer.onfinish = () => choose(index + 1);
    } else if (timer.playState === 'paused') timer.play();
    if (!dataSaver && timer.playState !== 'finished') {
      preloadTimer = setTimeout(() => load((index + 1) % tabs.length),
        Math.max(0, interval * .62 - timer.currentTime));
    }
  }
  function clearClock() {
    if (timer) {
      timer.onfinish = null;
      timer.cancel();
      timer = null;
    }
  }
  function resetClock() {
    clearClock();
    schedule();
  }

  async function choose(target) {
    const request = ++revision;
    const i = (target + tabs.length) % tabs.length;
    selected = i;
    const pic = load(i);
    try {
      await pic.decode();
    } catch {
      if (request !== revision) return;
      if (!pic.naturalWidth) {
        pic.removeAttribute('srcset');
        pic.src = 'works/' + scenes[i].id + '.jpg';
        try { await pic.decode(); } catch {
          if (request === revision) {
            selected = index;
            setPaused(true);
            resetClock();
          }
          return;
        }
      }
    }
    if (request !== revision) return;
    // On rapid swipes, complete the visible fade before swapping its base layer.
    // Only the most recent request can change the title or its target.
    if (fade) {
      fade.updatePlaybackRate(4);
      await fade.finished;
      if (request !== revision) return;
    }
    if (i !== index) {
      const previous = images[index];
      previous.classList.replace('current','departing');
      previous.setAttribute('aria-hidden', 'true');
      pic.classList.remove('departing');
      pic.classList.toggle('outward', i % 2 === 1);
      pic.classList.add('current');
      pic.removeAttribute('aria-hidden');
      stage.append(pic);
      if (motion.matches) previous.remove();
      else {
        fade = pic.animate([{opacity:0},{opacity:1}],
          {duration:paused ? 740 : 1650, easing:'cubic-bezier(.36,.05,.24,1)'});
        fade.finished.then(() => { previous.remove(); fade = null; });
      }
      tabs[index].removeAttribute('aria-current');
      index = i;
      tabs[index].setAttribute('aria-current', 'true');
      caption.querySelector('b').textContent = String(index + 1).padStart(2, '0');
      work.href = '#work-' + scenes[index].id;
      work.querySelector('span').textContent = scenes[index].name;
      if (!motion.matches) caption.animate(
        [{opacity:.32, transform:'translateY(4px)'},{opacity:1, transform:'translateY(0)'}],
        {duration:640, easing:'ease-out'});
    }
    resetClock();
  }
  function setPaused(value) {
    paused = value;
    toggle.setAttribute('aria-label', paused ? '开始轮播' : '暂停轮播');
    toggle.querySelector('use').setAttribute('href', paused ? '#i-play' : '#i-pause');
    caption.setAttribute('aria-live', paused ? 'polite' : 'off');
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
  motion.addEventListener('change', () => {
    if (motion.matches) { fade?.finish(); setPaused(true); }
  });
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
