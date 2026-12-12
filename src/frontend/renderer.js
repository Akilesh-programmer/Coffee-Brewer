import MarkdownIt from 'markdown-it';
import katex from 'katex';
import createDOMPurify from 'dompurify';
import hljs from 'highlight.js/lib/core';
import javascript from 'highlight.js/lib/languages/javascript';
import java from 'highlight.js/lib/languages/java';
import python from 'highlight.js/lib/languages/python';
import bash from 'highlight.js/lib/languages/bash';
import json from 'highlight.js/lib/languages/json';
import xml from 'highlight.js/lib/languages/xml';
import css from 'highlight.js/lib/languages/css';
import sql from 'highlight.js/lib/languages/sql';

for (const [name, language] of Object.entries({ javascript, js: javascript, java, python, py: python, bash, sh: bash, json, html: xml, xml, css, sql })) {
  hljs.registerLanguage(name, language);
}

const md = new MarkdownIt({ html: false, linkify: true, breaks: true, typographer: true });
const escape = md.utils.escapeHtml;
const purify = createDOMPurify(window);

md.block.ruler.before('fence', 'math_block', (state, startLine, endLine, silent) => {
  const first = state.src.slice(state.bMarks[startLine] + state.tShift[startLine], state.eMarks[startLine]).trim();
  if (!first.startsWith('\\[')) return false;
  let line = startLine;
  let content = first.slice(2);
  while (!content.includes('\\]') && ++line < endLine) {
    content += '\n' + state.src.slice(state.bMarks[line] + state.tShift[line], state.eMarks[line]);
  }
  const close = content.indexOf('\\]');
  if (close < 0) return false;
  if (silent) return true;
  const token = state.push('math_block', 'div', 0);
  token.content = content.slice(0, close).trim();
  state.line = line + 1;
  return true;
}, { alt: ['paragraph', 'reference', 'blockquote', 'list'] });

md.inline.ruler.before('escape', 'math_inline', (state, silent) => {
  if (state.src.slice(state.pos, state.pos + 2) !== '\\(') return false;
  const close = state.src.indexOf('\\)', state.pos + 2);
  if (close < 0) return false;
  if (!silent) {
    const token = state.push('math_inline', 'span', 0);
    token.content = state.src.slice(state.pos + 2, close);
  }
  state.pos = close + 2;
  return true;
});

function renderMath(content, displayMode) {
  try { return katex.renderToString(content, { displayMode, throwOnError: false, trust: false, output: 'html', strict: 'ignore' }); }
  catch { return escape(content); }
}
md.renderer.rules.math_block = (tokens, index) => `<div class="math-block">${renderMath(tokens[index].content, true)}</div>`;
md.renderer.rules.math_inline = (tokens, index) => renderMath(tokens[index].content, false);
md.renderer.rules.fence = (tokens, index) => {
  const token = tokens[index];
  const language = token.info.trim().split(/\s+/)[0].toLowerCase();
  const code = hljs.getLanguage(language) ? hljs.highlight(token.content, { language }).value : escape(token.content);
  return `<div class="codebox"><div class="codehead"><span>${escape(language || 'code')}</span><button class="copy-code" type="button">Copy code</button></div><pre><code>${code}</code></pre></div>`;
};
const linkOpen = md.renderer.rules.link_open || ((tokens, index, options, env, self) => self.renderToken(tokens, index, options));
md.renderer.rules.link_open = (tokens, index, options, env, self) => {
  tokens[index].attrSet('target', '_blank');
  tokens[index].attrSet('rel', 'noopener noreferrer');
  return linkOpen(tokens, index, options, env, self);
};

window.renderChatMarkdown = source => purify.sanitize(md.render(String(source ?? '')), {
  ADD_TAGS: ['math', 'semantics', 'annotation', 'mrow', 'mi', 'mn', 'mo', 'msup', 'msub', 'mfrac', 'msqrt', 'mroot', 'mtext', 'mspace', 'mstyle', 'mtable', 'mtr', 'mtd'],
  ADD_ATTR: ['encoding', 'mathvariant', 'display', 'xmlns']
});
