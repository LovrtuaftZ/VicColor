'use strict';
(() => {
  const $ = id => document.getElementById(id);
  const columns = 'since_us frame_us before_render_us render_us after_render_us present_us max_gl_wait_us fx_world_us fx_stage_us world_count editor focused'.split(' ');
  const withLoad = [...columns,'loading'];
  const extended = [...withLoad,'fx_field_points','fx_field_draws','fx_culled','fx_quads','fx_reused'];
  const stages = ['渲染前','渲染中','渲染后','显示交换','最长栅栏','世界特效','视口特效'];
  const graph = $('chart');
  const fmt = t => t < 0 ? '—' : (t/1000).toFixed(2);
  const seconds = t => (t/1e6).toFixed(3);
  const state = a => a[10] ? 'edit' : a[9] ? 'live' : 'empty';
  const desc = a => a[10] ? '工作台' : a[9] ? '世界播放' : '无活跃特效';
  let allRows=[], filtered=[], pick, longest, bins, maxTime, duration, width, generation=0;
  let budget=16667;
  const text = (id,x) => $(id).textContent = x;
  function parse(tsv) {
    const lines=tsv.replace(/^\uFEFF/,'').replace(/[\r\n]+$/,'').split(/\r?\n/);
    const header=[columns,withLoad,extended].find(set=>lines[0]===set.join('\t'));
    if (!header) throw new Error('列名不符。请使用 VicColor 在 logs 目录生成的原始 TSV。');
    if (lines.length<2 || lines.length>60001) throw new Error('文件需包含 1–60,000 帧。');
    const result = [];
    for(let i=1;i<lines.length;i++){
      const entry=lines[i];
      if(entry.length>220 || !/^\d{1,10}(?:\t-?\d{1,10}){11,17}$/.test(entry))throw new Error('第 '+(i+1)+' 行格式不正确。');
      const a=entry.split('\t').map(Number);
      if(a.length!==header.length || (header.length>12 && ![0,1].includes(a[12])) || a.some(x => x < -1 || x > 2147483647) || a[0] < (result.length ? result.at(-1)[0] : 0) || a[1]<0 ||
          (a.length>13 && (a.slice(13).some(x=>x<0) || a[17]>a[16])) ||
          a[9]<0 || ![0,1].includes(a[10]) || ![0,1].includes(a[11])) throw new Error('第 '+(i+1)+' 行有异常数字或时间倒退。');
      a.index=i;
      result.push(a);
    }
    return result;
  }
  function setFile(tsv,name) {
    const rows=parse(tsv);
    $('ioerror').hidden=true;
    text('sourceName',name);
    allRows=rows;
    const end=allRows.at(-1);
    duration=Math.max(end[0]+end[1],1);
    const marked=rows[0].length>=13;
    $('loadingMode').value='all';
    $('loadingMode').disabled=!marked;
    text('fileDetails',rows.length.toLocaleString()+' 帧　'+seconds(duration)+' 秒　'+(marked?'其中 '+rows.filter(a=>a[12]).length+' 帧遇到资源加载界面':'这份日志没有加载标记'));
    $('filter').value='all';
    $('focused').checked=false;
    filter();
  }
  function error(message) {
    text('ioerror',message+' 当前图表仍显示上一份有效记录。');
    $('ioerror').hidden=false;
  }
  async function open(file) {
    const session=++generation;
    if(!file || !file.name.toLowerCase().endsWith('.tsv') || file.size>16*1024*1024) return error('请选择 16 MiB 以内的 .tsv 文件。');
    try {
      const s=await file.text();
      if(session===generation) setFile(s,file.name);
    } catch(e){if(session===generation)error(e.message);}
  }
  function example(reload=false){
    generation++;
    const input=$(reload?'reloadRows':'sample');
    if(input){
      setFile(input.textContent,reload?'示例 · 资源重载':'示例 · 游戏内编排与播放');
      return;
    }
    // Standalone viewer. These numbers illustrate the file format, not measured performance.
    const lines=[extended.join('\t')];
    let start=0;
    for(let i=0;i<240;i++){
      const edit=Number(i>=60&&i<150), live=Number(i>=150);
      const loading=Number(reload&&i>=105&&i<120);
      const present=i===205?22000:500;
      const fence=i===54?18700:0;
      const pre=500+(i===109&&loading?177000:0);
      const render=4300+(i*137%1600)+edit*1900+live*1200+fence+loading*9200;
      const post=600+present;
      const frame=pre+render+post;
      lines.push([start,frame,pre,render,post,present,fence,live*1200,edit*1650,live,edit,1,loading,live*524288,live*2,live?0:i%2,live*9500,live&&i>111?9500:0].join('\t'));
      start+=frame;
    }
    setFile(lines.join('\n'),reload?'模拟 · 资源加载':'模拟 · 空场、编辑和播放');
  }
  $('example').onclick=()=>example();
  $('reloadExample').onclick=()=>example(true);
  $('load').onclick=() => $('upload').click();
  $('upload').onchange=e=>{const file=e.target.files[0];e.target.value='';if(file)return open(file);};
  window.addEventListener('dragover',e=>{e.preventDefault();e.dataTransfer.dropEffect='copy';});
  window.addEventListener('drop',e=>{e.preventDefault();open(e.dataTransfer.files[0]);});
  ['filter','budget','focused','loadingMode'].forEach(id=>$(id).addEventListener('change',filter));
  let baseline=null, selected=null;
  function snapshot(sorted) {
    const label=id=>$(id).selectedOptions[0].textContent;
    const tags=[$('sourceName').textContent,label('filter')];
    if($('loadingMode').disabled) tags.push('加载状态未知');
    else if($('loadingMode').value!=='all') tags.push(label('loadingMode'));
    if($('focused').checked) tags.push('有焦点');
    return {name:tags.join(' · '),values:sorted.map(row=>row[1])};
  }
  function compare() {
    const rows=$('comparisonRows');
    rows.replaceChildren();
    $('comparison').hidden=!baseline||!selected;
    $('pin').disabled=!selected;
    $('unpin').hidden=!baseline;
    $('pin').textContent=baseline?'替换对照':'固定为对照';
    if(!baseline||!selected)return;
    function add(name,item) {
      const list=item.values;
      const n=list.length;
      const q=p=>list[n-Math.ceil(n*p)];
      const row=rows.insertRow();
      const rate=100*list.reduce((sum,t)=>sum+Number(t>budget),0)/n;
      const values=[name+' · '+item.name,n.toLocaleString(),fmt(q(.50)),fmt(q(.95)),fmt(q(.99)),fmt(list[0]),rate.toFixed(2)+'%'];
      for(const part of values) row.insertCell().textContent=part;
      return {p95:q(.95),rate};
    }
    const a=add('对照',baseline), b=add('当前',selected);
    const signed=value=>Math.abs(value)<.005?'0.00':(value>0?'+':'−')+Math.abs(value).toFixed(2);
    text('delta','当前组相对对照组的 P95 变化为 '+signed((b.p95-a.p95)/1000)+' ms，超预算帧占比变化为 '+signed(b.rate-a.rate)+' 个百分点。');
  }
  $('pin').onclick=()=>{if(selected){baseline=selected;compare();}};
  $('unpin').onclick=()=>{baseline=null;compare();};
  function filter(){
    budget=Math.round(1e6/Number($('budget').value));
    const mode=$('filter').value, active=$('focused').checked;
    const loading=$('loadingMode').value;
    filtered=allRows.filter(a=>(mode==='all'||state(a)===mode)&&(!active||a[11])&&
      (loading==='all'||a[12]===Number(loading)));
    $('results').hidden=!filtered.length;
    $('emptySet').hidden=!!filtered.length;
    const sorted=filtered.slice().sort((a,b)=>b[1]-a[1]);
    selected=sorted.length?snapshot(sorted):null;
    compare();
    if(!filtered.length)return;
    const n=sorted.length;
    const slow=filtered.reduce((y,a)=>y+(a[1]>budget),0);
    text('framesLimit',fmt(budget)+' ms · '+(100*slow/n).toFixed(2)+'%');
    text('framesP95',fmt(sorted[n-Math.ceil(n*.95)][1]));
    text('framesP99',fmt(sorted[n-Math.ceil(n*.99)][1]));
    text('framesSlow',slow.toLocaleString());
    text('framesN',n.toLocaleString());
    longest=sorted[0];
    maxTime=Math.max(1.15*budget,longest[1]*1.08,1000);
    const table=$('topFrames');
    table.replaceChildren();
    for (const a of sorted.slice(0,12)){
      const tr=table.insertRow();
      tr.dataset.frame=String(a.index);
      const link=document.createElement('button');
      link.type='button';
      link.textContent='#'+a.index;
      link.onclick=()=>{choose(a);graph.focus({preventScroll:true});graph.scrollIntoView({block:'center'});};
      tr.insertCell().append(link);
      for (const v of [seconds(a[0]),fmt(a[1]),fmt(a[5]),fmt(a[6]),fmt(a[7]),fmt(a[8]),(a[12]?'加载 · ':'')+desc(a)])tr.insertCell().textContent=v;
    }
    choose(longest);
  }
  function describe(a){
    const over=a[1]>budget;
    const note=over?'这一帧超出预算。':'这一帧在预算内。';
    if(a[12])return note+'这一帧遇到资源加载界面，可能包含图集重建、光影编译等步骤。请与 logs/latest.log 的资源重载时间对照。';
    if(a[1]<=0)return '时间过短，分辨率不足。';
    const major=[5,6,7,8].filter(i=>a[i]>=.5*a[1]);
    if(major.length)return note+major.map(i=>stages[i-2]).join('、')+'占到整帧的一半以上。需要结合 JVM 和系统记录再判断。';
    if(a[4]>.5*a[1])return note+'渲染后的时间较长。可检查帧率上限、垂直同步和窗口焦点。';
    if(a[2]>.5*a[1])return note+'主要耗时出现在渲染前，可同时检查区块更新、游戏逻辑和 JVM 日志。';
    return note+'四项细分计时都没有单项覆盖半帧。可结合渲染前、中、后的分布继续定位。';
  }
  function choose(a) {
    if(!a||!filtered.length)return;
    pick=a;
    const i=filtered.indexOf(a);
    text('frameTitle','#'+a.index+'　'+fmt(a[1])+' ms');
    text('workload',a.length===18?
      'GPU 星场 '+a[13].toLocaleString()+' 点 · '+a[14]+' 次绘制　/　剔除 '+a[15]+' 层　/　四边形 '+a[16].toLocaleString()+' 个 · 复用 '+a[17].toLocaleString()+' 个':
      '此版本的日志没有绘制计数');
    text('frameMeta',seconds(a[0])+' s　/　'+(a[12]?'资源加载 · ':'')+desc(a)+'　/　'+a[9]+' 个实例　/　'+(a[11]?'有焦点':'未聚焦'));
    text('frameHint',describe(a));
    $('prev').disabled=i<=0;
    $('next').disabled=i===filtered.length-1;
    const parent=$('frameMeters');
    parent.replaceChildren();
    stages.forEach((name,k)=>{
      const value=a[k+2];
      const row=document.createElement('div');
      row.append(name);
      const bg=document.createElement('s'), bar=document.createElement('i');
      bar.style.width=Math.min(100,Math.max(0,value)*100/Math.max(a[1],1))+'%';
      bg.append(bar);
      const label=document.createElement('b');
      label.textContent=fmt(value);
      row.append(bg,label);
      parent.append(row);
    });
    for(const row of $('topFrames').rows)row.classList.toggle('chosen',+row.dataset.frame===a.index);
    draw();
  }
  const x0=54, pad=12, base=188, head=12, h=222;
  function draw(){
    width=graph.clientWidth-x0-pad;
    if(width<=0||!filtered.length)return;
    const ratio=Math.max(1,Math.min(3,window.devicePixelRatio||1));
    graph.width=Math.ceil(graph.clientWidth*ratio);
    graph.height=h*ratio;
    const ctx=graph.getContext('2d');
    ctx.scale(ratio,ratio);
    const count=Math.max(20,Math.floor(width/4));
    bins=Array(count).fill(null);
    for(const a of filtered){
      const k=Math.min(count-1,Math.floor(count*a[0]/duration));
      if(!bins[k]||bins[k][1]<a[1])bins[k]=a;
    }
    const y = us=>base-(base-head)*us/maxTime;
    ctx.font='11px Consolas,monospace';
    ctx.textAlign='right';
    ctx.textBaseline='middle';
    for(const tick of [0,.25,.5,.75,1]){
      const py=y(maxTime*tick);
      ctx.fillStyle='#d8e4e9';ctx.fillRect(x0,py,width,1);
      if(Math.abs(py-y(budget))>13){
        ctx.fillStyle='#526779';ctx.fillText((maxTime*tick/1000).toFixed(1),x0-6,py);
      }
    }
    const step=width < 400 ? .5 : .25;
    for(let t=0;t<=1;t+=step){
      ctx.textAlign=t===0?'left':t===1?'right':'center';
      ctx.fillStyle='#526779';ctx.fillText((t*duration/1e6).toFixed(1)+'s',x0+width*t,base+20);
    }
    bins.forEach((a,i)=>{
      if(!a)return;
      const height=Math.max(2,base-y(a[1]));
      ctx.fillStyle=a[1]>budget?'#c35b27':'#147d74';
      ctx.fillRect(x0+width*i/count,base-height,Math.max(1,width/count-1),height);
    });
    ctx.fillStyle='#af4413';
    ctx.textAlign='right';
    ctx.fillText(fmt(budget),x0-6,y(budget));
    ctx.fillRect(x0,y(budget),width,1);
    const x=x0+width*pick[0]/duration;
    ctx.fillStyle='#3645b0';ctx.fillRect(x,head,1,base-head);
    ctx.beginPath();ctx.arc(x,y(pick[1]),4.2,0,Math.PI*2);ctx.fill();
  }
  function at(x){
    if(!filtered.length||!bins)return;
    const i=Math.min(bins.length-1,Math.max(0,Math.floor((x-x0)/width*bins.length)));
    for(let j=0;j<bins.length;j++)if(bins[i-j]||bins[i+j])return bins[i-j]||bins[i+j];
  }
  graph.onclick=e=>choose(at(e.offsetX));
  graph.onmousemove=e=>{
    const a=at(e.offsetX);
    graph.title=a?'#'+a.index+'　'+seconds(a[0])+' s　'+fmt(a[1])+' ms':'';
  };
  function move(step){choose(filtered[filtered.indexOf(pick)+step]);}
  graph.onkeydown=e=>{
    switch(e.key) {
      case 'ArrowLeft':move(-1);break;
      case 'ArrowRight':move(1);break;
      case 'Home':choose(filtered[0]);break;
      case 'End':choose(filtered.at(-1));break;
      default:return;
    }
    e.preventDefault();
  };
  $('prev').onclick=()=>move(-1);
  $('next').onclick=()=>move(1);
  $('worst').onclick=()=>choose(longest);
  window.addEventListener('resize',draw);
  example(location.hash==='#reload');
})();
