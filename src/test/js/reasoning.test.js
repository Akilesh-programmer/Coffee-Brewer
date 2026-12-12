const assert = require('node:assert/strict');
const parse = require('../../main/resources/static/js/reasoning.js');

const sample = '<think>\nLet me reason through the problem.\n</exit>\n\nThe answer is **42**.';
assert.deepEqual(parse(sample), {
  reasoning: 'Let me reason through the problem.',
  answer: 'The answer is **42**.',
  active: false,
  hasReasoning: true
});
assert.equal(parse('<think>Working').active, true);
assert.equal(parse('<think>Working</think>Done').answer, 'Done');
assert.equal(parse('<thi').answer, '');
assert.equal(parse('A normal reply').answer, 'A normal reply');
console.log('Reasoning parser checks passed.');
