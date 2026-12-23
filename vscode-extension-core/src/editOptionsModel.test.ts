// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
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

test('marks each cell of a string list or a table that holds a string which the server rejects', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        { kind: 'stringList', bindId: 'names', label: 'Names:' },
        {
          kind: 'table',
          label: 'Pairs',
          columns: [
            { bindId: 'keys', name: 'Key' },
            { bindId: 'details', name: 'Detail', detail: true },
          ],
        },
      ],
      values: { names: ['good', 'bad', 'constructor'], keys: ['k'], details: ['d'] },
      errors: { names: 'Not <a> name', details: 'Not a detail' },
      valueErrors: { names: { bad: 'Not <a> name' }, details: { d: 'Not a detail' } },
    }),
    { nonce: 'n0' },
  );

  assert.match(html, /<input type="text" value="good">/);
  assert.match(
    html,
    /<input type="text" class="invalid" value="bad" title="Not &lt;a&gt; name" aria-invalid="true">/,
  );
  // A string that is a key of every object is not a rejected string.
  assert.match(html, /<input type="text" value="constructor">/);
  assert.match(html, /<input type="text" value="k">/);
  assert.match(
    html,
    /<input type="text" class="detail invalid" value="d" placeholder="Detail" aria-label="Detail" title="Not a detail" aria-invalid="true">/,
  );
  assert.match(html, /<div class="error">Not &lt;a&gt; name<\/div>/);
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

test('renders no input for a row without a cell in a column of a table', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'table',
          label: 'Parameters',
          columns: [
            { bindId: 'names', name: 'Name' },
            { bindId: 'defaults', name: 'Default value' },
          ],
        },
      ],
      values: { names: ['a', 'b'], defaults: [null, ''] },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /<div class="table-row"><input type="text" value="a"><span class="no-cell"><\/span><button/,
  );
  assert.match(
    html,
    /<div class="table-row"><input type="text" value="b"><input type="text" value=""><button/,
  );
  // the row of the Add button has a cell in each column
  assert.match(
    html,
    /<template><div class="table-row"><input type="text" value=""><input type="text" value=""><button/,
  );
});

test('renders a detail cell with the name of its column as a placeholder, and leaves the column out of the header', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'table',
          label: 'Parameters',
          columns: [
            { bindId: 'names', name: 'Name' },
            { bindId: 'defaults', name: 'Default value', detail: true },
          ],
        },
      ],
      values: { names: ['a', 'b'], defaults: [null, '1'] },
    }),
    { nonce: 'n0' },
  );

  assert.match(html, /<div class="table compact detailed" data-kind="table"/);
  assert.match(html, /<div class="table-row header"><span>Name<\/span><button/);
  // A row without the cell keeps a hidden place for it, so the script reads the cells in the order of the columns.
  assert.match(
    html,
    /<div class="cells"><input type="text" value="a"><span class="no-cell" hidden><\/span><\/div><button/,
  );
  assert.match(
    html,
    /<div class="cells"><input type="text" value="b"><input type="text" class="detail" value="1" placeholder="Default value" aria-label="Default value"><\/div><button/,
  );
  // The row of the Add button has the cell.
  assert.match(
    html,
    /<template><div class="table-row"><div class="cells"><input type="text" value=""><input type="text" class="detail" value="" placeholder="Default value" aria-label="Default value"><\/div><button/,
  );
});

test('shows the buttons that move a row only for a table with their labels', () => {
  const columns = [{ bindId: 'names', name: '' }];
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'table',
          label: 'Ordered',
          columns,
          moveUpLabel: 'Move up',
          moveDownLabel: 'Move down',
        },
        { kind: 'table', label: 'Plain', columns: [{ bindId: 'others', name: '' }] },
      ],
      values: { names: ['a', 'b', 'c'], others: ['d'] },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /value="b"><button type="button" class="secondary move-row" data-move="up" title="Move up" aria-label="Move up">\u2191<\/button><button type="button" class="secondary move-row" data-move="down" title="Move down" aria-label="Move down">\u2193<\/button><button type="button" class="secondary remove-row">Remove</,
  );
  assert.match(html, /value="d"><button type="button" class="secondary remove-row">Remove</);
});

test('gives the header the columns of a row only in a table with a row order or a detail column', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'table',
          label: 'Ordered',
          columns: [{ bindId: 'names', name: 'Name' }],
          moveUpLabel: 'Move up',
          moveDownLabel: 'Move down',
        },
        { kind: 'table', label: 'Plain', columns: [{ bindId: 'others', name: 'Other' }] },
      ],
      values: { names: ['a'], others: ['b'] },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /<div class="table compact" data-kind="table" data-columns="\[&quot;names&quot;]">\n<div class="table-row header"><span>Name<\/span><button type="button" class="secondary move-row"/,
  );
  // A table without them keeps its header and its style.
  assert.match(
    html,
    /<div class="table" data-kind="table" data-columns="\[&quot;others&quot;]">\n<div class="table-row header"><span>Other<\/span><span><\/span><\/div>/,
  );
});

test('disables the button that moves the first row up and the button that moves the last row down', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'table',
          label: 'Ordered',
          columns: [{ bindId: 'names', name: '' }],
          moveUpLabel: 'Move up',
          moveDownLabel: 'Move down',
        },
        {
          kind: 'table',
          label: 'One row',
          columns: [{ bindId: 'others', name: '' }],
          moveUpLabel: 'Move up',
          moveDownLabel: 'Move down',
        },
      ],
      values: { names: ['a', 'b'], others: ['c'] },
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /value="a"><button [^>]*data-move="up"[^>]* disabled>\u2191<\/button><button [^>]*data-move="down"[^>]*aria-label="Move down">\u2193</,
  );
  assert.match(
    html,
    /value="b"><button [^>]*data-move="up"[^>]*aria-label="Move up">\u2191<\/button><button [^>]*data-move="down"[^>]* disabled>\u2193</,
  );
  assert.match(
    html,
    /value="c"><button [^>]*data-move="up"[^>]* disabled>\u2191<\/button><button [^>]*data-move="down"[^>]* disabled>\u2193<\/button><button type="button" class="secondary remove-row">Remove</,
  );
});

test('shows the preview of a form under its controls', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [{ kind: 'string', bindId: 'name', prefix: 'Name:', suffix: '' }],
      values: { name: 'run' },
      preview: { label: 'Signature Preview', text: 'func run(a <-chan int)' },
      sessionId: 7,
    }),
    { nonce: 'n0' },
  );

  assert.match(
    html,
    /value="run"><\/div>\n<div class="block-label" id="preview-label">Signature Preview<\/div>\n<pre class="preview" id="preview" role="note" aria-labelledby="preview-label">func run\(a &lt;-chan int\)<\/pre>\n<div class="buttons">/,
  );
});

test('shows no preview for a form without it', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [{ kind: 'string', bindId: 'name', prefix: 'Name:', suffix: '' }],
      values: { name: 'run' },
    }),
    { nonce: 'n0' },
  );

  assert.doesNotMatch(html, /id="preview"/);
  assert.match(html, /value="run"><\/div>\n<div class="buttons">/);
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

test('shows the label of a multi selector above its list box', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'multiSelector',
          bindId: 'targets',
          elements: [{ text: 'a' }, { text: 'b' }],
          multiple: true,
          allowsEmpty: false,
          label: 'Fields <x>',
        },
      ],
      values: { targets: [] },
    }),
    { nonce: 'n0' },
  );

  assert.match(html, /<div class="block-label">Fields &lt;x&gt;<\/div>\n<select class="selector"/);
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

test('puts the select all buttons under a list of checkboxes, and not under a checkbox inside it', () => {
  const html = renderEditOptionsHtml(
    params({
      components: [
        {
          kind: 'group',
          label: 'Members',
          children: [
            {
              kind: 'checkboxList',
              checkboxes: [
                {
                  bindId: 'foo',
                  label: 'foo()',
                  children: [{ kind: 'checkbox', bindId: 'abstract', label: 'Make abstract' }],
                },
                { bindId: 'bar', label: 'bar()' },
              ],
            },
          ],
        },
      ],
      values: { foo: true, abstract: false, bar: false },
      selectAllLabel: 'Select all',
      unselectAllLabel: 'Unselect all',
    }),
    { nonce: 'n0' },
  );

  assert.equal(
    html.match(/<fieldset>[\s\S]*<\/fieldset>/)?.[0],
    [
      '<fieldset><legend>Members</legend>',
      '<div class="checkbox-list">',
      '<div class="row"><input type="checkbox" id="c0" data-bind="foo" data-kind="checkbox" checked><label for="c0">foo()</label></div>',
      '<div class="children" data-parent="c0">',
      '<div class="row"><input type="checkbox" id="c1" data-bind="abstract" data-kind="checkbox"><label for="c1">Make abstract</label></div>',
      '</div>',
      '<div class="row"><input type="checkbox" id="c2" data-bind="bar" data-kind="checkbox"><label for="c2">bar()</label></div>',
      '<div class="row">' +
        '<button type="button" class="secondary select-all" data-selected="true">Select all</button>' +
        '<button type="button" class="secondary select-all" data-selected="false">Unselect all</button>' +
        '</div>',
      '</div>',
      '</fieldset>',
    ].join('\n'),
  );
});

test('shows no select all buttons for a list of one checkbox, for checkboxes outside a list, or without the labels', () => {
  const checkboxes = [
    { bindId: 'a', label: 'a' },
    { bindId: 'b', label: 'b' },
  ];
  const labels = { selectAllLabel: 'Select all', unselectAllLabel: 'Unselect all' };
  const forms = [
    params({ components: [{ kind: 'checkboxList', checkboxes: [checkboxes[0]] }], ...labels }),
    params({
      components: checkboxes.map((checkbox) => ({ ...checkbox, kind: 'checkbox' as const })),
      ...labels,
    }),
    params({ components: [{ kind: 'checkboxList', checkboxes }] }),
  ];

  for (const form of forms) {
    assert.doesNotMatch(renderEditOptionsHtml(form, { nonce: 'n0' }), /class="checkbox-list"/);
  }
});

test('accepts only well-formed messages of the webview', () => {
  assert.deepEqual(parseEditOptionsMessage({ type: 'cancel' }), { type: 'cancel' });
  assert.deepEqual(
    parseEditOptionsMessage({ type: 'submit', values: { a: true, b: ['x', null], c: {} } }),
    {
      type: 'submit',
      values: { a: true, b: ['x', null] },
    },
  );
  assert.deepEqual(parseEditOptionsMessage({ type: 'change', values: { a: 'x', b: 1 } }), {
    type: 'change',
    values: { a: 'x', b: 1 },
  });
  assert.equal(parseEditOptionsMessage({ type: 'submit' }), undefined);
  assert.equal(parseEditOptionsMessage({ type: 'change' }), undefined);
  assert.equal(parseEditOptionsMessage({ type: 'preview', values: {} }), undefined);
  assert.equal(parseEditOptionsMessage('submit'), undefined);
});
