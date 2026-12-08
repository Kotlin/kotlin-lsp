import assert from 'node:assert/strict';
import { test } from 'node:test';
import {
  type EditOptionsParams,
  parseEditOptionsMessage,
  renderEditOptionsHtml,
} from './editOptionsModel';

function params(overrides: Partial<EditOptionsParams>): EditOptionsParams {
  return {
    title: 'Edit contract',
    components: [],
    values: {},
    okLabel: 'OK',
    cancelLabel: 'Cancel',
    addLabel: 'Add',
    removeLabel: 'Remove',
    ...overrides,
  };
}

test('renders the values of the controls', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        { kind: 'string', bindId: 'contract', prefix: 'Contract:', suffix: '' },
        { kind: 'number', bindId: 'count', prefix: 'At least', suffix: 'lines', min: 0, max: 10 },
        {
          kind: 'dropdown',
          bindId: 'mode',
          prefix: 'Mode:',
          suffix: '',
          options: [
            { key: 'A', label: 'a' },
            { key: 'B', label: 'b' },
          ],
        },
      ],
      values: { contract: '_ -> fail', count: 3, mode: 'B' },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /<label for="c0">Contract:<\/label><input type="text" id="c0" data-bind="contract" data-kind="string" value="_ -&gt; fail">/,
  );
  assert.match(
    html,
    /<label for="c1">At least<\/label><input type="number"[^>]* value="3"><span>lines<\/span>/,
  );
  assert.match(html, /<option value="B" selected>b<\/option>/);
});

test('puts the children of a checkbox into a group that the checkbox enables', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'checkbox',
          bindId: 'impure',
          label: 'Impure',
          children: [{ kind: 'string', bindId: 'mutates', prefix: 'Mutates:', suffix: '' }],
        },
      ],
      values: { impure: true, mutates: 'this' },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /<input type="checkbox" id="c0" data-bind="impure" data-kind="checkbox" checked>/,
  );
  assert.match(
    html,
    /<div class="children" data-parent="c0">\n<div class="row"><label for="c1">Mutates:/,
  );
});

test('renders the radio buttons of one bindId as one group', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        { kind: 'radioButton', bindId: 'mode', key: 'A', label: 'a' },
        {
          kind: 'radioButton',
          bindId: 'mode',
          key: 'B',
          label: 'b',
          children: [{ kind: 'string', bindId: 'text', prefix: 'Text:', suffix: '' }],
        },
      ],
      values: { mode: 'B', text: '' },
      errors: { mode: 'Bad mode' },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /<input type="radio" id="c0" name="mode" value="A" data-bind="mode" data-kind="radioButton"><label for="c0">a<\/label>/,
  );
  assert.match(
    html,
    /<input type="radio" id="c1" name="mode" value="B" data-bind="mode" data-kind="radioButton" checked>/,
  );
  assert.match(
    html,
    /<div class="children" data-parent="c1">\n<div class="row"><label for="c2">Text:/,
  );
  assert.equal(html.match(/Bad mode/g)?.length, 1);
});

test('shows the message of a value which is not valid', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [{ kind: 'string', bindId: 'contract', prefix: 'Contract:', suffix: '' }],
      values: { contract: 'bad' },
      errors: { contract: 'Wrong <value>' },
    }),
    { nonce: 'n0' },
  );

  assert.match(html, /value="bad" class="invalid">/);
  assert.match(html, /<div class="error">Wrong &lt;value&gt;<\/div>/);
});

test('escapes the text of the server and keeps the HTML of a description', () => {
  const html = renderEditOptionsHtml(
    params({
      title: '<b>Title</b>',
      components: [
        {
          kind: 'string',
          bindId: 'x',
          prefix: 'A "label"',
          suffix: '',
          description: 'Use <code>this</code>',
        },
      ],
    }),
    { nonce: 'n0' },
  );

  assert.match(html, /<h2>&lt;b&gt;Title&lt;\/b&gt;<\/h2>/);
  assert.match(html, /A &quot;label&quot;/);
  assert.match(
    html,
    /<span class="help" tabindex="0" aria-describedby="(c\d+)">\?<div class="help-popup" id="\1" role="tooltip">Use <code>this<\/code><\/div><\/span><\/div>/,
  );
  assert.match(html, /script-src 'nonce-n0'/);
});

test('shows the description of a radio button behind a help sign and the one of a table under it', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'radioButton',
          bindId: 'typeComparison',
          key: 'INSTANCEOF',
          label: 'instanceof',
          description: '<table><tr><td>yes</td></tr></table>',
        },
        {
          kind: 'table',
          label: 'Names',
          columns: [{ bindId: 'names', name: '' }],
          description: 'One per row',
        },
      ],
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /<label for="c0">instanceof<\/label><span class="help" tabindex="0" aria-describedby="c1">\?<div class="help-popup" id="c1" role="tooltip"><table><tr><td>yes<\/td><\/tr><\/table><\/div><\/span><\/div>/,
  );
  assert.match(html, /<div class="description">One per row<\/div>/);
  assert.doesNotMatch(html, /<div class="description"><table>/);
});

test('renders a row of inputs for each element of a string list', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [{ kind: 'stringList', bindId: 'names', label: 'Names' }],
      values: { names: ['a', 'b'] },
    }),
    { nonce: 'n0' },
  );

  assert.match(html, /data-kind="table" data-columns="\[&quot;names&quot;\]"/);
  assert.equal(html.match(/<div class="table-row"><input type="text" value="[ab]">/g)?.length, 2);
});

test('renders a multi selector as a list box', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'multiSelector',
          bindId: 'targets',
          elements: [{ text: 'a', secondaryText: 'pkg' }, { text: 'b' }, { text: 'c' }],
          multiple: true,
          allowsEmpty: false,
        },
      ],
      values: { targets: [0, 2] },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /<select class="selector" size="3" multiple data-bind="targets" data-kind="multiSelector">/,
  );
  assert.match(
    html,
    /<option value="0" selected>a \(pkg\)<\/option><option value="1">b<\/option><option value="2" selected>c<\/option>/,
  );
});

test('groups the elements of a multi selector by their group name', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'multiSelector',
          bindId: 'members',
          elements: [
            { text: 'a', groupName: 'Child' },
            { text: 'x', groupName: 'Parent' },
            { text: 'b', groupName: 'Child' },
            { text: 'n' },
          ],
          multiple: true,
          allowsEmpty: true,
        },
      ],
      values: { members: [2] },
    }),
    { nonce: 'n0' },
  );

  assert.match(html, /<select class="selector" size="6" multiple/);
  assert.match(
    html,
    /<optgroup label="Child"><option value="0">a<\/option><option value="2" selected>b<\/option><\/optgroup>/,
  );
  assert.match(
    html,
    /<\/optgroup><optgroup label="Parent"><option value="1">x<\/option><\/optgroup><option value="3">n<\/option><\/select>/,
  );
});

test('shows no group header when all elements of a multi selector are in one group', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'multiSelector',
          bindId: 'members',
          elements: [
            { text: 'b', groupName: 'Child' },
            { text: 'a', groupName: 'Child' },
          ],
          multiple: true,
          allowsEmpty: true,
        },
      ],
      values: {},
    }),
    { nonce: 'n0' },
  );

  assert.doesNotMatch(html, /<optgroup/);
  assert.match(html, /<option value="0">b<\/option><option value="1">a<\/option>/);
});

test('renders a group with column labels as a grid, with only the box of a checkbox without a label', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'group',
          label: 'Declarations',
          columnLabels: ['Exported'],
          children: [
            {
              kind: 'horizontalStack',
              children: [
                { kind: 'checkbox', bindId: 'method.0', label: 'Get() int' },
                { kind: 'checkbox', bindId: 'exported.0', label: '' },
              ],
            },
          ],
        },
      ],
      values: { 'method.0': false, 'exported.0': true },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /<div class="grid-cell grid-label">Declarations<\/div>\n<div class="grid-cell grid-label">Exported<\/div>/,
  );
  assert.match(
    html,
    /data-bind="method\.0" data-kind="checkbox"><label for="c0">Get\(\) int<\/label>/,
  );
  assert.match(
    html,
    /data-bind="exported\.0" data-kind="checkbox" checked aria-label="Exported: Get\(\) int"><\/div>/,
  );
  assert.doesNotMatch(html, /<fieldset>/);
});

test('renders a group without column labels as before', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'group',
          label: 'Declarations',
          children: [{ kind: 'checkbox', bindId: 'method.0', label: '' }],
        },
      ],
      values: { 'method.0': false },
    }),
    { nonce: 'n0' },
  );

  assert.match(html, /<fieldset><legend>Declarations<\/legend>/);
  assert.match(html, /data-bind="method\.0" data-kind="checkbox"><label for="c0"><\/label>/);
  assert.doesNotMatch(html, /class="grid"/);
});

test('accepts only well-formed messages of the webview', () => {
  assert.deepEqual(parseEditOptionsMessage({ type: 'cancel' }), { type: 'cancel' });
  assert.deepEqual(
    parseEditOptionsMessage({ type: 'submit', values: { a: true, b: ['x'], c: {} } }),
    {
      type: 'submit',
      values: { a: true, b: ['x'] },
    },
  );
  assert.equal(parseEditOptionsMessage({ type: 'submit' }), undefined);
  assert.equal(parseEditOptionsMessage('submit'), undefined);
});
