(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const icon = (id, cls = '') => '<svg class="' + cls + '" aria-hidden="true"><use href="#i-' + id + '"/></svg>';
  const node = (name, text, cls) => {
    const el = document.createElement(name);
    if (cls) el.className = cls;
    if (text !== undefined) el.textContent = text;
    return el;
  };
  const works = window.VicColorWorks;
  const byId = new Map(works.map(work => [work.id, work]));
  const featured = ['vow', 'celestial', 'oracle', 'fiesta'];
  const demos = window.VicColorLocalMedia || {};
  const clipFor = id => demos[id] || (featured.includes(id) ? 'media/' + id + '.mp4' : null);
  const posterFor = id => featured.includes(id) ? 'media/' + id + '.webp' : 'works/' + id + '.jpg';
  const preview = w => w.show ? '/vicpreview show ' + w.id : '/vicpreview studio:' + w.id;
  const quantity = w => w.show ? w.number + ' 个实例' : w.count + ' 层';
  const time = seconds => String(Math.floor(seconds / 60)).padStart(2, '0') + ':' + String(Math.floor(seconds % 60)).padStart(2, '0');
  const press = (name, key, value) => {
    for (const b of $(name).querySelectorAll('button[data-' + key + ']')) {
      b.setAttribute('aria-pressed', String(b.dataset[key] === value));
    }
  };
  function toggleMenu(open) {
    $('nav').classList.toggle('open', open);
    $('menu').setAttribute('aria-expanded', open);
    $('menu').setAttribute('aria-label', open ? '收起导航' : '显示导航');
    $('menu').innerHTML = icon(open ? 'cross' : 'menu');
  }
  $('menu').onclick = () => toggleMenu(!$('nav').classList.contains('open'));
  document.addEventListener('click', event => {
    if (!event.composedPath().includes($('menu')) && $('nav').classList.contains('open')) toggleMenu(false);
  });
  document.addEventListener('keydown', e => {
    if (e.key === 'Escape' && $('nav').classList.contains('open')) { toggleMenu(false); $('menu').focus(); }
  });
  const links = [...document.querySelectorAll('#nav a[href^="#"], .bar a[href="#versions"]')];
  const sections = links.map(link => document.querySelector(link.hash));
  let active;
  const updateNav = () => {
    let i = sections.length - 1;
    while (i > 0 && sections[i].getBoundingClientRect().top >= innerHeight * .45) i--;
    const next = links[i];
    if (next === active) return;
    active?.removeAttribute('aria-current');
    active = next;
    active?.setAttribute('aria-current', 'location');
  };
  window.addEventListener('scroll', updateNav, { passive:true });
  window.addEventListener('resize', updateNav);
  updateNav();

  // The video is requested only after playback or seeking. Other frames stay as posters.
  const movie = $('movie'), scrub = $('scrub'), detail = $('detail');
  let slide = 0, seekTo = null;
  function videoStatus(playing) {
    const action = playing ? '暂停' : movie.ended ? '重播' : '播放';
    $('play').innerHTML = icon(playing ? 'pause' : 'play') + '<span>' + action + '演示</span>';
    $('play').setAttribute('aria-label', action + byId.get(featured[slide]).name + '实机演示');
  }
  function position(fraction) {
    const seconds = byId.get(featured[slide]).ticks / 20;
    scrub.value = Math.round(fraction * 1000);
    scrub.style.setProperty('--p', (fraction * 100) + '%');
    scrub.setAttribute('aria-valuetext', time(seconds * fraction) + ' / ' + time(seconds));
    $('elapsed').textContent = time(seconds * fraction);
    $('total').textContent = time(seconds);
  }
  function loadFilm() {
    if (!movie.getAttribute('src')) {
      movie.poster = $('still').getAttribute('src');
      movie.src = clipFor(featured[slide]);
      movie.preload = 'auto';
      movie.load();
    }
    movie.hidden = false;
    $('still').hidden = true;
  }
  function toSlide(index) {
    movie.pause();
    seekTo = null;
    movie.removeAttribute('src');
    movie.removeAttribute('poster');
    movie.load();
    movie.hidden = true;
    slide = (index + featured.length) % featured.length;
    const w = byId.get(featured[slide]);
    $('still').src = posterFor(w.id);
    $('still').alt = w.name + '。' + w.brief;
    $('still').hidden = false;
    $('featured').textContent = w.name + ' ';
    $('featured').insertAdjacentHTML('beforeend', icon('north'));
    $('featured').setAttribute('aria-label', '打开' + w.name + '作品详情');
    $('slide-type').textContent = w.series;
    $('slide-index').textContent = String(slide + 1).padStart(2, '0');
    movie.setAttribute('aria-label', w.name + ' · Minecraft 无声实机演示');
    position(0);
    videoStatus(false);
  }
  $('prev').onclick = () => toSlide(slide - 1);
  $('next').onclick = () => toSlide(slide + 1);
  $('featured').onclick = () => showWork(featured[slide], featured);
  $('play').onclick = async () => {
    if (!movie.paused) return movie.pause();
    loadFilm();
    try { await movie.play(); }
    catch (err) { if (err.name !== 'AbortError') posterFallback(); }
  };
  $('stage').onclick = e => { if (e.target === movie || e.target === $('still')) $('play').click(); };
  function posterFallback() {
    $('still').hidden = false;
    movie.hidden = true;
    videoStatus(false);
    notify('当前浏览器无法播放演示，仍可查看实拍和指令。');
  }
  movie.addEventListener('error', () => { if (movie.getAttribute('src')) posterFallback(); });
  movie.addEventListener('play', () => videoStatus(true));
  movie.addEventListener('pause', () => videoStatus(false));
  movie.addEventListener('ended', () => videoStatus(false));
  movie.addEventListener('timeupdate', () => {
    if (movie.duration && seekTo === null) position(movie.currentTime / movie.duration);
  });
  function seek() {
    if (seekTo === null || !Number.isFinite(movie.duration)) return;
    movie.currentTime = movie.duration * seekTo;
    seekTo = null;
  }
  movie.addEventListener('loadedmetadata', seek);
  scrub.oninput = () => {
    seekTo = Number(scrub.value) / 1000;
    position(seekTo);
    loadFilm();
    seek();
  };
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) document.querySelectorAll('video').forEach(video => video.pause());
  });
  toSlide(0);

  // Filter names, English titles, ranges, IDs and usage text together.
  const terms = new Map(works.map(w => [w.id, [w.name,w.en,w.series,w.range,w.brief,w.id,preview(w)].join(' ').toLowerCase()]));
  const choose = (el, list) => list.forEach(text => $(el).add(new Option(text, text)));
  choose('range', ['微型','近景','场地','远景','巨构']);
  choose('series', [...new Set(works.filter(w => !w.show).map(w => w.series))]);
  const pageSize = 12;
  let kind = 'all', matches = works, visible = 0;
  function tile(w) {
    const button = node('button', undefined, 'tile');
    button.dataset.id = w.id;
    button.setAttribute('aria-label', w.name + '，' + w.series + '，查看实拍与指令');
    const cover = node('span', undefined, 'cover');
    const img = new Image(672, 378);
    img.alt = '';
    img.loading = 'lazy';
    img.decoding = 'async';
    img.src = 'works/' + w.id + '.jpg';
    cover.append(img);
    if (w.show) cover.append(node('i','合演'));
    if (clipFor(w.id)) cover.insertAdjacentHTML('beforeend', icon('play', 'watch'));
    const title = node('span',w.name,'title');
    title.insertAdjacentHTML('beforeend', icon('north'));
    const info = node('span',undefined,'info');
    for (const text of [w.series,w.range,quantity(w)]) info.append(node('span',text));
    button.append(cover, title, info);
    button.onclick = () => showWork(w.id, matches.map(item => item.id));
    return button;
  }
  function appendPage() {
    const end = Math.min(visible + pageSize, matches.length);
    for (const work of matches.slice(visible, end)) $('gallery').append(tile(work));
    visible = end;
    $('more').hidden = visible >= matches.length;
    $('page-info').textContent = visible === 0 ? '换个关键词，或清除筛选看看。' : visible + ' / ' + matches.length;
  }
  function filter() {
    const words = $('query').value.trim().toLowerCase().split(/\s+/);
    matches = works.filter(w => (kind === 'all' || (kind === 'show') === Boolean(w.show))
      && (!$('series').value || w.series === $('series').value)
      && (!$('range').value || w.range === $('range').value)
      && words.every(q => terms.get(w.id).includes(q)));
    press('types', 'kind', kind);
    $('results').hidden = matches.length === works.length;
    $('results').querySelector('span').textContent = '找到 ' + matches.length + ' 件作品';
    $('gallery').replaceChildren();
    visible = 0;
    appendPage();
  }
  $('types').onclick = e => {
    const t = e.target.closest('[data-kind]');
    if (!t) return;
    kind = t.dataset.kind;
    if (kind === 'show') {
      $('series').value = '';
      $('range').value = '';
    }
    filter();
  };
  $('series').onchange = () => { if ($('series').value) kind = 'work'; filter(); };
  $('range').onchange = filter;
  $('query').oninput = filter;
  $('more').onclick = e => {
    const first = visible;
    appendPage();
    if (e.detail === 0) $('gallery').children[first]?.focus();
  };
  $('reset').onclick = () => {
    $('query').value = $('series').value = $('range').value = '';
    kind = 'all';
    filter();
    $('query').focus({preventScroll:true});
  };
  filter();

  let timer;
  function notify(message) {
    const toast = $('toast');
    (detail.open ? detail : document.body).append(toast);
    clearTimeout(timer);
    toast.textContent = message;
    toast.hidden = false;
    timer = setTimeout(() => toast.hidden = true, 2600);
  }
  async function copy(id) {
    const credit = id === 'credit-preview';
    const text = $(id).textContent;
    try { await navigator.clipboard.writeText(text); }
    catch {
      const selection = window.getSelection();
      const range = document.createRange();
      range.selectNodeContents($(id));
      selection.removeAllRanges();
      selection.addRange(range);
      let copied = false;
      try { copied = document.execCommand('copy'); } catch { /* selection stays visible */ }
      if (!copied) { notify(credit ? '已选中署名，请手动复制。' : '已选中指令，请手动复制。'); return; }
      selection.removeAllRanges();
    }
    notify(credit ? '已复制署名，请核对来源和改动。' : '已复制，回到游戏粘贴即可。');
  }
  document.addEventListener('click', e => {
    const b = e.target.closest('[data-copy]');
    if (b) copy(b.dataset.copy);
  });
  function line(id, command, name) {
    const row = node('div',undefined,'cmdline');
    const code = node('code',command);
    const button = node('button',undefined,'copy');
    code.id = id;
    button.innerHTML = icon('copy') + '复制';
    button.dataset.copy = id;
    button.setAttribute('aria-label','复制' + name);
    row.append(code,button);
    return row;
  }
  let current, list, mode = 'preview', previousHash = '';
  const ids = works.map(w => w.id);
  function commands() {
    const box = $('instructions');
    press('mode', 'mode', mode);
    box.replaceChildren();
    const moving = current.id === 'comet';
    if (mode === 'preview') {
      box.append(line('try', preview(current),'试演指令'), node('p',
        current.show ? '在试演台拖动时间轴，旋转视角。选中右侧的工程，就能单独编辑。' :
        '在本机打开实时创作。可以直接修改参数、材质和关键帧，另存为自己的工程。'));
      if (moving) box.append(node('p','进入世界播放后移动几步，就能看见身后的轨迹。'));
      return;
    }
    const tag = 'tag=vc_' + current.id;
    box.append(line('play-world',current.cmd + ' ' + tag,'世界播放指令'));
    box.append(node('p', '需要命令权限。' + (moving ? '播放后向前跑几步再回头看，原地不动时看不到完整拖尾。'
      : current.range === '巨构' || current.show ? '建议在高空或开阔场地平视前方，给整场演出留出空间。' : '面向开阔处，复制到游戏聊天栏执行。')));
    const details = node('details');
    details.append(node('summary','暂停、定位与停止'));
    details.append(node('p','播放后先暂停，再复制定位指令。滑杆只调整要复制的时间，1 秒为 20 刻。'));
    details.append(line('pause','/particlevic pause ' + tag,'暂停指令'));
    const when = node('label',undefined,'timing'), slider = node('input'), t = node('span');
    slider.type = 'range';
    slider.max = current.ticks - 1;
    slider.min = 0;
    slider.value = current.cue;
    slider.setAttribute('aria-label','选择演出时间');
    when.append(slider, t);
    details.append(when,line('seek','','定位指令'),line('resume','/particlevic resume ' + tag,'继续指令'),line('stop','/particlevic stop ' + tag,'停止指令'));
    box.append(details);
    slider.oninput = () => {
      t.textContent = slider.value + 't · ' + (Number(slider.value)/20).toFixed(2) + ' 秒';
      $('seek').textContent = '/particlevic seek ' + tag + ' time=' + slider.value + 't';
    };
    slider.oninput();
  }
  $('mode').onclick = e => {
    const b = e.target.closest('[data-mode]');
    if (b) { mode = b.dataset.mode; commands(); }
  };
  function setHash(hash) {
    try { history.replaceState(null,'',location.pathname + location.search + hash); }
    catch { if (hash) location.hash = hash; }
  }
  function showWork(id, group) {
    if (!byId.has(id)) return;
    movie.pause();
    if (!detail.open) {
      previousHash = location.hash.startsWith('#work-') ? '#works' : location.hash;
      mode = 'preview';
    }
    list = group?.includes(id) ? group : ids;
    current = byId.get(id);
    $('detail-index').textContent = current.series + '　' + (list.indexOf(id)+1) + ' / ' + list.length;
    $('d-prev').disabled = $('d-next').disabled = list.length === 1;
    $('d-en').textContent = current.en.toUpperCase();
    $('detail-title').textContent = current.name;
    $('d-brief').textContent = current.brief;
    $('d-meta').replaceChildren(...[current.range,quantity(current),(current.ticks / 20) + ' 秒'].map(x => node('span',x)));
    $('d-art').querySelector('video')?.pause();
    const videoURL = clipFor(id);
    if (videoURL) {
      const v = node('video');
      v.poster = posterFor(id);
      v.src = videoURL;
      v.preload = 'metadata';
      v.playsInline = v.controls = v.muted = true;
      v.setAttribute('aria-label',current.name + '无声实机演示');
      $('d-art').replaceChildren(v);
      v.addEventListener('error', () => {
        if (!v.isConnected) return;
        const still = new Image();
        still.src = posterFor(id);
        still.alt = byId.get(id).name;
        v.replaceWith(still);
        notify('演示未能加载，已切换到实拍画面。');
      });
    } else {
      const img = new Image();
      img.src = posterFor(id);
      img.alt = current.name + '游戏画面';
      $('d-art').replaceChildren(img);
    }
    const related = current.items || works.filter(w => w.items?.includes(id)).map(w => w.id);
    $('d-related').replaceChildren();
    if (related.length) {
      $('d-related').append(node('span',current.show ? '组成工程' : '参与合演'));
      for (const r of related) {
        const button = node('button',byId.get(r).name);
        button.onclick = () => showWork(r, ids);
        $('d-related').append(button);
      }
    } else {
      $('d-related').append(node('span','工程 ID'),node('code','studio:' + id));
    }
    commands();
    if (!detail.open) detail.showModal();
    if (!detail.contains(document.activeElement)) $('close').focus({ preventScroll:true });
    detail.scrollTop = 0;
    setHash('#work-' + id);
  }
  const sceneWork = $('scene-work');
  sceneWork.addEventListener('click', e => {
    if (!detail.showModal || e.button || e.metaKey || e.ctrlKey || e.altKey || e.shiftKey) return;
    e.preventDefault();
    showWork(sceneWork.hash.slice(6), [...document.querySelectorAll('[data-scene]')].map(btn => btn.dataset.scene));
  });
  function cycle(d) { showWork(list[(list.indexOf(current.id)+d+list.length)%list.length],list); }
  $('d-prev').onclick = () => cycle(-1);
  $('d-next').onclick = () => cycle(1);
  $('close').onclick = () => detail.close();
  detail.addEventListener('click', e => {
    if (e.target !== detail) return;
    const r = detail.getBoundingClientRect();
    if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) detail.close();
  });
  detail.addEventListener('keydown', e => {
    if (e.target.matches('video, input') || e.altKey || e.ctrlKey) return;
    if (e.key === 'ArrowRight') cycle(1);
    if (e.key === 'ArrowLeft') cycle(-1);
  });
  detail.addEventListener('close', () => {
    $('d-art').querySelector('video')?.pause();
    $('d-art').replaceChildren();
    $('toast').hidden = true;
    if (location.hash.startsWith('#work-')) setHash(previousHash);
  });
  function deepLink() {
    const hash = location.hash;
    if (hash.startsWith('#work-') && byId.has(hash.slice(6))) showWork(hash.slice(6),ids);
    else if (detail.open) detail.close();
  }
  window.addEventListener('hashchange',deepLink);
  deepLink();

  const steps = [
    ['library','实时创作 · 工程库','/vicpreview studio:blush'],
    ['curves','怦然 · 缩放关键帧','/vicpreview studio:blush'],
    ['rehearse','合演 · 在试演台选择工程','/vicpreview show']
  ];
  $('steps').onclick = e => {
    const item = e.target.closest('[data-step]');
    if (!item) return;
    const k = item.dataset.step;
    press('steps','step',k);
    const [img,desc,cmd] = steps[k];
    $('lesson-img').src = 'media/' + img + '.webp';
    $('lesson-img').alt = $('lesson-caption').textContent = desc;
    $('lesson-cmd').textContent = cmd;
  };
  const cinema = $('cinema'), film = $('film');
  $('premiere-film').addEventListener('click', e => {
    if (!cinema.showModal || e.button || e.metaKey || e.ctrlKey || e.altKey || e.shiftKey) return;
    e.preventDefault();
    $('official-trailer').click();
  });
  $('films').addEventListener('click', e => {
    const link = e.target.closest('.screenings a');
    if (!link || !cinema.showModal || e.button || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
    e.preventDefault();
    movie.pause();
    $('film-title').textContent = link.querySelector('strong').textContent;
    $('film-error').hidden = true;
    $('film-file').href = film.src = link.href;
    film.poster = link.querySelector('img').src;
    cinema.showModal();
    film.play().catch(() => { /* Native controls remain available if autoplay is blocked. */ });
  });
  film.addEventListener('error', () => { if (cinema.open && film.error) $('film-error').hidden = false; });
  $('film-close').onclick = () => cinema.close();
  cinema.addEventListener('click', e => { if (e.target === cinema) cinema.close(); });
  cinema.addEventListener('close', () => {
    film.pause();
    film.removeAttribute('src');
    film.load();
  });

  // The draft is local to the page. Only a deliberate copy action uses the clipboard.
  const creditWork = $('credit-work');
  const creditChange = $('credit-change');
  for (const show of [true, false]) {
    const group = node('optgroup');
    group.label = show ? '大型合演' : '内置工程';
    for (const work of works.filter(w => Boolean(w.show) === show)) {
      group.append(new Option(work.name, work.id));
    }
    creditWork.append(group);
  }
  creditWork.value = 'celestial';
  function refreshCredit() {
    const work = byId.get(creditWork.value);
    const change = creditChange.value.trim() || '未修改';
    $('credit-preview').textContent = '《' + work.name + '》 · Lovic / VicColor-星芒 · ' +
      'https://github.com/LovrtuaftZ/VicColor · CC BY 4.0 · https://creativecommons.org/licenses/by/4.0/ · ' + change;
  }
  creditWork.addEventListener('change', refreshCredit);
  creditChange.addEventListener('input', refreshCredit);
  refreshCredit();
  $('credit-fields').hidden = false;
  document.querySelector('[data-copy="credit-preview"]').hidden = false;

  const release = $('release');
  const packages = {
    current: ['26.1.2', 'Fabric', release.querySelector('p').textContent],
    forge: ['1.20.1', 'Forge', '使用 Java 17 或更高版本和 Forge 47.x。整合包实测为 Forge 47.4.2，脚本运行库已内置。'],
    fabric: ['1.20.1', 'Fabric', '使用 Java 17 或更高版本、Fabric Loader 0.15.0 或更高版本和对应的 Fabric API。整合包实测为 Java 21、Loader 0.18.4 和 Fabric API 0.92.7。']
  };
  function selectPackage(key) {
    const [version, loader, info] = packages[key];
    const filename = 'VicColor-' + version + '-' + loader.toLowerCase() + '-2.0.0.jar';
    press('loaders','loader',key);
    release.querySelector('h3').textContent = loader + ' ' + version + ' · 2.0.0';
    release.querySelector('p').textContent = info;
    release.querySelector('code').textContent = filename;
    if (window.VicColorLocalMedia) {
      const link = release.querySelector('a');
      link.href = '../01-模组/' + filename;
      link.removeAttribute('target');
      link.download = filename;
      link.innerHTML = icon('download') + '保存安装包';
      release.querySelector('small').textContent = '来自随附的模组目录。请将安装包放入对应实例的 mods 文件夹。';
    }
  }
  $('loaders').onclick = e => {
    const button = e.target.closest('[data-loader]');
    if (button) selectPackage(button.dataset.loader);
  };
  selectPackage('current');

  // A fine ribbon of original dots behind the stage. No perpetual animation loop.
  const canvas = $('dust');
  const ctx = canvas.getContext('2d');
  function ribbon() {
    const w = canvas.clientWidth, h = canvas.clientHeight, dpr = Math.min(2, devicePixelRatio || 1);
    if (!w || !h || !ctx) return;
    canvas.width = w*dpr; canvas.height = h*dpr;
    ctx.setTransform(dpr,0,0,dpr,0,0);
    let seed = 47;
    const random = () => ((seed = seed * 16807 % 2147483647)-1)/2147483646;
    const mobile = w < 881;
    const count = mobile ? 2100 : 4700;
    for (let i=0; i<count; i++) {
      const u = random(), s = random()-.5;
      const y = mobile ? .48 - u*.46 + Math.sin(9*u)*.073 + s*.15 : .85 - .74*u + .245*Math.sin(7.4*u-.9) + .16*Math.sin(13*u+1.1+s*.74) + s*.16;
      const fade = mobile ? Math.max(0,u-.34)*1.75 : Math.min(1, Math.abs(u-.21)*4+.06);
      const x = u*w, dy = y*h + (random()-.5)*28 + Math.sin(s*12+u*10)*17;
      ctx.globalAlpha = fade*(.11+random()*.42);
      ctx.fillStyle = i%3 ? '#e78f92' : '#da8a45';
      const r = random();
      ctx.beginPath();
      ctx.arc(x,dy,.4+r*r*r*(mobile ? .83 : 1.1),0,Math.PI*2);
      ctx.fill();
    }
    for (const [x,y,s] of (mobile ? [[.79,.14,10],[.91,.31,5]] : [[.035,.18,8],[.411,.22,10],[.955,.85,8],[.9,.08,4],[.36,.79,6]])) {
      ctx.save();
      ctx.translate(x*w,y*h);
      ctx.fillStyle = '#d96171';
      ctx.globalAlpha = .63;
      ctx.beginPath();
      ctx.moveTo(0,-s);
      for (let k=0;k<4;k++) {
        ctx.quadraticCurveTo(0,0,s,0);
        ctx.rotate(Math.PI/2);
      }
      ctx.fill();
      ctx.restore();
    }
  }
  ribbon();
  if (typeof ResizeObserver === 'function') new ResizeObserver(ribbon).observe(canvas);
  else window.addEventListener('resize',ribbon);
})();
