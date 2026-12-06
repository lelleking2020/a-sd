'use strict';
/* Tiny software 3D skin viewer (orthographic, canvas 2D, no libraries). */
window.SkinViewer = (function () {
  const W = 300, H = 380, S = 8.6, TILT = 0.2;

  function normalize(img) {
    const legacy = img.height === 32;
    const c = document.createElement('canvas');
    c.width = 64; c.height = 64;
    const x = c.getContext('2d');
    x.imageSmoothingEnabled = false;
    x.drawImage(img, 0, 0);
    if (legacy) {
      const src = document.createElement('canvas');
      src.width = 64; src.height = 32;
      src.getContext('2d').drawImage(img, 0, 0);
      const fl = (sx, sy, w, h, dx, dy) => {
        x.save(); x.translate(dx + w, dy); x.scale(-1, 1);
        x.drawImage(src, sx, sy, w, h, 0, 0, w, h); x.restore();
      };
      const limb = (u, v, nu, nv) => {
        fl(u + 4, v, 4, 4, nu + 4, nv);          // top
        fl(u + 8, v, 4, 4, nu + 8, nv);          // bottom
        fl(u + 8, v + 4, 4, 12, nu, nv + 4);     // old left -> new right
        fl(u + 4, v + 4, 4, 12, nu + 4, nv + 4); // front
        fl(u, v + 4, 4, 12, nu + 8, nv + 4);     // old right -> new left
        fl(u + 12, v + 4, 4, 12, nu + 12, nv + 4); // back
      };
      limb(0, 16, 16, 48);
      limb(40, 16, 32, 48);
    }
    return { tex: c, legacy };
  }

  function parts(slim, legacy) {
    const aw = slim ? 3 : 4;
    const p = [
      { c: [0, 28, 0], s: [8, 8, 8], uv: [0, 0], ov: [32, 0], inf: 0.5 },
      { c: [0, 18, 0], s: [8, 12, 4], uv: [16, 16], ov: legacy ? null : [16, 32], inf: 0.25 },
      { c: [-(4 + aw / 2), 18, 0], s: [aw, 12, 4], uv: [40, 16], ov: legacy ? null : [40, 32], inf: 0.25 },
      { c: [4 + aw / 2, 18, 0], s: [aw, 12, 4], uv: [32, 48], ov: legacy ? null : [48, 48], inf: 0.25 },
      { c: [-2, 6, 0], s: [4, 12, 4], uv: [0, 16], ov: legacy ? null : [0, 32], inf: 0.25 },
      { c: [2, 6, 0], s: [4, 12, 4], uv: [16, 48], ov: legacy ? null : [0, 48], inf: 0.25 }
    ];
    return p;
  }

  function create(canvas) {
    const ctx = canvas.getContext('2d');
    const K = canvas.width / W;
    let tex = null, legacy = false, slim = false;
    let yaw = 0.6, auto = true, raf = 0, last = performance.now(), drag = null, resume = 0, dead = false;

    function proj(p) {
      const y0 = p[1] - 16;
      const x1 = p[0] * Math.cos(yaw) + p[2] * Math.sin(yaw);
      const z1 = -p[0] * Math.sin(yaw) + p[2] * Math.cos(yaw);
      const y2 = y0 * Math.cos(TILT) - z1 * Math.sin(TILT);
      const z2 = y0 * Math.sin(TILT) + z1 * Math.cos(TILT);
      return [W / 2 + x1 * S, H / 2 + 6 - y2 * S, z2];
    }
    const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];

    function drawBox(c, gs, ts, uv) {
      const [gw, gh, gd] = gs, [tw, th, td] = ts, [u, v] = uv;
      const hw = gw / 2, hh = gh / 2, hd = gd / 2;
      const F = [
        { n: [0, 0, 1], o: [-hw, hh, hd], u: [gw, 0, 0], v: [0, -gh, 0], r: [u + td, v + td, tw, th], sh: 0 },
        { n: [0, 0, -1], o: [hw, hh, -hd], u: [-gw, 0, 0], v: [0, -gh, 0], r: [u + 2 * td + tw, v + td, tw, th], sh: 0.18 },
        { n: [-1, 0, 0], o: [-hw, hh, -hd], u: [0, 0, gd], v: [0, -gh, 0], r: [u, v + td, td, th], sh: 0.12 },
        { n: [1, 0, 0], o: [hw, hh, hd], u: [0, 0, -gd], v: [0, -gh, 0], r: [u + td + tw, v + td, td, th], sh: 0.12 },
        { n: [0, 1, 0], o: [-hw, hh, -hd], u: [gw, 0, 0], v: [0, 0, gd], r: [u + td, v, tw, td], sh: 0 },
        { n: [0, -1, 0], o: [-hw, -hh, hd], u: [gw, 0, 0], v: [0, 0, -gd], r: [u + td + tw, v, tw, td], sh: 0.35 }
      ];
      for (const f of F) {
        const nz = proj(f.n)[2] - proj([0, 0, 0])[2];
        if (nz <= 0.001) continue;
        const o = add(c, f.o);
        const p0 = proj(o), p1 = proj(add(o, f.u)), p2 = proj(add(o, f.v));
        const rw = f.r[2], rh = f.r[3];
        ctx.setTransform(K * (p1[0] - p0[0]) / rw, K * (p1[1] - p0[1]) / rw, K * (p2[0] - p0[0]) / rh, K * (p2[1] - p0[1]) / rh, K * p0[0], K * p0[1]);
        ctx.drawImage(tex, f.r[0], f.r[1], rw, rh, 0, 0, rw, rh);
        if (f.sh > 0) {
          ctx.fillStyle = `rgba(0,0,0,${f.sh})`;
          ctx.fillRect(0, 0, rw, rh);
        }
      }
    }

    function frame(now) {
      if (dead) return;
      const dt = Math.min(0.05, (now - last) / 1000); last = now;
      if (auto && !drag) yaw += dt * 0.7;
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      ctx.imageSmoothingEnabled = false;
      if (!tex) {
        ctx.fillStyle = '#9a9ab0'; ctx.font = `${14 * K}px Segoe UI, sans-serif`; ctx.textAlign = 'center';
        ctx.fillText('No skin loaded', canvas.width / 2, canvas.height / 2);
      } else {
        // shadow
        ctx.fillStyle = 'rgba(0,0,0,0.35)';
        ctx.beginPath(); ctx.ellipse(canvas.width / 2, K * (H / 2 + 6 + 16 * S * Math.cos(TILT)), K * 46, K * 10, 0, 0, Math.PI * 2); ctx.fill();
        const list = parts(slim, legacy).map((p) => ({ p, z: proj(p.c)[2] })).sort((a, b) => a.z - b.z);
        for (const { p } of list) {
          drawBox(p.c, p.s, p.s, p.uv);
          if (p.ov) drawBox(p.c, [p.s[0] + p.inf * 2, p.s[1] + p.inf * 2, p.s[2] + p.inf * 2], p.s, p.ov);
        }
      }
      raf = requestAnimationFrame(frame);
    }

    canvas.addEventListener('pointerdown', (e) => { drag = { x: e.clientX, yaw }; canvas.setPointerCapture(e.pointerId); });
    canvas.addEventListener('pointermove', (e) => { if (drag) yaw = drag.yaw + (e.clientX - drag.x) * 0.012; });
    const up = () => { drag = null; };
    canvas.addEventListener('pointerup', up);
    canvas.addEventListener('pointercancel', up);
    raf = requestAnimationFrame(frame);

    return {
      setSkin(img, isSlim) { const n = normalize(img); tex = n.tex; legacy = n.legacy; slim = !!isSlim; },
      setSlim(v) { slim = !!v; },
      clear() { tex = null; },
      destroy() { dead = true; cancelAnimationFrame(raf); }
    };
  }
  return { create };
})();
