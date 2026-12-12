const $ = id => document.getElementById(id);
const MOOD_EMOJI = { sleepy: '😴', happy: '😄', stressed: '😵‍💫', energetic: '⚡', focused: '🎯', cozy: '🧣', adventurous: '🧭' };
const TEMP_EMOJI = { hot: '🔥', cold: '🧊', any: '🎲' };
const state = { moods: [], temperatures: [], mood: null, temperature: null, model: null, busy: false, lastText: '' };

const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

function toast(text) {
  const e = $('toast');
  e.textContent = text;
  e.classList.add('show');
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => e.classList.remove('show'), 4000);
}

async function request(path, options = {}) {
  const r = await fetch(path, { headers: { 'Content-Type': 'application/json' }, ...options });
  const d = await r.json().catch(() => ({}));
  if (!r.ok) throw Error(d.error || d.detail || d.message || `Request failed (${r.status})`);
  return d;
}

function setView(view, tag, tagState) {
  $('empty').hidden = view !== 'empty';
  $('loading').hidden = view !== 'loading';
  $('recipe').hidden = view !== 'recipe';
  $('copy').hidden = view !== 'recipe';
  $('outputTag').textContent = tag;
  $('outputTag').dataset.state = tagState || '';
}

function renderOptions() {
  $('moodGrid').innerHTML = state.moods.map(m =>
    `<button class="mood" role="radio" aria-checked="${state.mood === m}" data-mood="${esc(m)}">
       <span class="emoji">${MOOD_EMOJI[m.toLowerCase()] || '☕'}</span><span>${esc(m)}</span></button>`).join('');
  $('temperatureOptions').innerHTML = state.temperatures.map(t =>
    `<button class="seg" role="radio" aria-checked="${state.temperature === t}" data-temp="${esc(t)}">
       ${TEMP_EMOJI[t.toLowerCase()] || ''} ${esc(t)}</button>`).join('');
  $('summary').textContent = state.mood ? `${state.mood.toLowerCase()} · ${state.temperature.toLowerCase()}` : '';
}

function renderModels(models, preferred) {
  const sel = $('modelSelect');
  if (!models.length) {
    sel.innerHTML = '<option>No models available</option>';
    sel.disabled = true;
    state.model = null;
    $('status').dataset.state = 'offline';
    return;
  }
  if (!models.includes(state.model)) state.model = models.includes(preferred) ? preferred : models[0];
  sel.innerHTML = models.map(m => `<option value="${esc(m)}" ${m === state.model ? 'selected' : ''}>${esc(m)}</option>`).join('');
  sel.disabled = false;
  $('status').dataset.state = 'online';
}

async function loadOptions() {
  try {
    const options = await request('/api/coffee/options');
    state.moods = options.moods;
    state.temperatures = options.temperatures;
    state.mood ??= state.moods[0];
    state.temperature ??= state.temperatures[0];
    renderOptions();
  } catch (e) { toast(e.message); }
}

async function loadModels() {
  $('status').dataset.state = 'loading';
  try {
    const m = await request('/api/models');
    renderModels(m.models || [], m.selected);
  } catch (e) {
    $('modelSelect').innerHTML = '<option>AI service unavailable</option>';
    $('modelSelect').disabled = true;
    $('status').dataset.state = 'offline';
    toast(e.message);
  }
}

$('moodGrid').onclick = e => {
  const b = e.target.closest('[data-mood]');
  if (b) { state.mood = b.dataset.mood; renderOptions(); }
};
$('temperatureOptions').onclick = e => {
  const b = e.target.closest('[data-temp]');
  if (b) { state.temperature = b.dataset.temp; renderOptions(); }
};
$('modelSelect').onchange = e => { state.model = e.target.value; };
$('refreshModels').onclick = loadModels;

$('brew').onclick = async () => {
  if (state.busy || !state.mood) return;
  state.busy = true;
  $('brew').disabled = true;
  $('brew').querySelector('.brew-label').textContent = 'Brewing…';
  setView('loading', 'generating', 'busy');
  try {
    const result = await request('/api/coffee/recommend', {
      method: 'POST',
      body: JSON.stringify({ mood: state.mood, temperature: state.temperature, model: state.model })
    });
    state.lastText = result.recommendation;
    $('recipe').innerHTML = window.renderChatMarkdown ? window.renderChatMarkdown(result.recommendation) : esc(result.recommendation);
    setView('recipe', `${result.mood} · ${result.temperature}`, 'done');
    if (innerWidth < 900) $('recipe').scrollIntoView({ behavior: 'smooth', block: 'start' });
  } catch (e) {
    setView('empty', 'error', 'error');
    toast(e.message);
  } finally {
    state.busy = false;
    $('brew').disabled = false;
    $('brew').querySelector('.brew-label').textContent = 'Brew it';
  }
};

$('copy').onclick = async () => {
  try { await navigator.clipboard.writeText(state.lastText); toast('Recipe copied'); }
  catch { toast('Could not copy'); }
};

loadOptions();
loadModels();
