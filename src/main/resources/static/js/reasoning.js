(function (root) {
  function parseReasoning(value) {
    const source = String(value ?? '');
    const start = source.search(/<think>/i);
    if (start < 0) {
      // Keep an opening tag fragment out of the answer while it is streaming.
      if (/^\s*<[^>]*$/.test(source)) return { reasoning: '', answer: '', active: true, hasReasoning: false };
      return { reasoning: '', answer: source, active: false, hasReasoning: false };
    }
    const afterOpen = source.slice(start + '<think>'.length);
    const close = /<\/(?:think|exit)>/i.exec(afterOpen);
    if (close) {
      return {
        reasoning: afterOpen.slice(0, close.index).trim(),
        answer: (source.slice(0, start) + afterOpen.slice(close.index + close[0].length)).trim(),
        active: false,
        hasReasoning: true
      };
    }
    return {
      reasoning: afterOpen.replace(/<[^>]*$/, '').trim(),
      answer: source.slice(0, start).trim(),
      active: true,
      hasReasoning: true
    };
  }
  root.parseReasoning = parseReasoning;
  if (typeof module !== 'undefined' && module.exports) module.exports = parseReasoning;
})(typeof window === 'undefined' ? globalThis : window);
