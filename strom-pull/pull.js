(() => {
  const hint = document.createElement('div');
  hint.setAttribute('role','status');
  hint.style.cssText='position:fixed;top:10px;left:50%;transform:translateX(-50%);z-index:20;background:#183c38;color:#dbfff5;border-radius:20px;padding:8px 16px;pointer-events:none;white-space:nowrap';
  hint.hidden=true;
  document.body.appendChild(hint);
  const de=document.documentElement.lang.startsWith('de');
  let start=null, armed=false, busy=false;
  function reset(){start=null;armed=false;if(!busy)hint.hidden=true;}
  const options={passive:true,capture:true};
  document.addEventListener('touchstart',e=>{
    reset();
    if(busy||e.touches.length!==1||document.scrollingElement.scrollTop>0||document.querySelector('dialog[open]'))return;
    if(e.target.closest('button,input,select,a,canvas,svg,.ttn-bottom-dock,[role="slider"]'))return;
    for(let n=e.target;n&&n!==document.body;n=n.parentElement)
      if(n.scrollTop>0||n.scrollHeight>n.clientHeight+1&&/auto|scroll/.test(getComputedStyle(n).overflowY))return;
    start=e.touches[0];
  },options);
  document.addEventListener('touchmove',e=>{
    if(!start)return;
    if(e.touches.length!==1||document.scrollingElement.scrollTop>0){reset();return;}
    const y=e.touches[0].clientY-start.clientY,x=Math.abs(e.touches[0].clientX-start.clientX);
    if(y < -8 || x>16 && x>Math.abs(y)){reset();return;}
    armed=y>=72&&y>x*1.5;
    hint.textContent=armed?(de?'Zum Aktualisieren loslassen':'Release to refresh'):(de?'Zum Aktualisieren ziehen':'Pull to refresh');
    hint.hidden=y<20;
  },options);
  document.addEventListener('touchcancel',reset,options);
  document.addEventListener('touchend',async e=>{
    const run=start&&armed&&!e.touches.length&&!busy;
    reset();if(!run)return;
    busy=true;hint.textContent=de?'Aktualisiere …':'Refreshing …';hint.hidden=false;
    try{await Promise.all([window.ttnPullRefresh(),new Promise(resolve=>setTimeout(resolve,350))]);}
    finally{busy=false;hint.hidden=true;}
  },options);
})();
