// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.

/**
 * The model and the HTML of the `intellij/editOptions` form. This module has no `vscode` import, so the tests run it in
 * plain Node.
 *
 * The server sends the components of an IntelliJ `OptPane` (`OptionComponentData` on the server), the value of each
 * control by `bindId`, and every user-visible string. The form renders the components with the theme colors of VS Code,
 * and the webview script collects the values when the user submits the form.
 */

export type OptionComponent =
  | CheckboxComponent
  | {
      kind: 'string';
      bindId: string;
      prefix: string;
      suffix: string;
      width?: number;
      description?: string | null;
    }
  | {
      kind: 'expandableString';
      bindId: string;
      label: string;
      separator: string;
      description?: string | null;
    }
  | {
      kind: 'number';
      bindId: string;
      prefix: string;
      suffix: string;
      min: number;
      max: number;
      integer?: boolean;
      description?: string | null;
    }
  | {
      kind: 'dropdown';
      bindId: string;
      prefix: string;
      suffix: string;
      options: { key: string; label: string }[];
    }
  | {
      // The radio buttons with the same `bindId` form a group. The value is the `key` of the selected radio button.
      kind: 'radioButton';
      bindId: string;
      key: string;
      label: string;
      children?: OptionComponent[];
      description?: string | null;
    }
  | { kind: 'stringList'; bindId: string; label: string; description?: string | null }
  | {
      // The value of a column is the list of its cells. A `null` cell is a row without a cell in that column.
      // With the labels of the move buttons, the order of the rows has a meaning, and the user can move a row.
      kind: 'table';
      label: string;
      columns: TableColumn[];
      description?: string | null;
      moveUpLabel?: string | null;
      moveDownLabel?: string | null;
    }
  | {
      kind: 'multiSelector';
      bindId: string;
      elements: SelectorElement[];
      multiple: boolean;
      allowsEmpty: boolean;
      label?: string | null;
    }
  // With `columnLabels` the group is a grid: each horizontal stack is a row, and its children are the cells.
  | { kind: 'group'; label: string; children: OptionComponent[]; columnLabels?: string[] | null }
  | { kind: 'horizontalStack'; children: OptionComponent[] }
  | { kind: 'separator'; label?: string | null }
  | { kind: 'settingLink'; label: string }
  | { kind: 'tabSet'; tabs: { label: string; children: OptionComponent[] }[] }
  // The server sends the checkboxes of a list or a panel without their `kind`.
  | { kind: 'checkboxList'; checkboxes: Omit<CheckboxComponent, 'kind'>[] }
  | { kind: 'checkboxPanel'; checkboxes: Omit<CheckboxComponent, 'kind'>[] };

/**
 * A column of a table. The cell of a detail column is under the first cell of its row and has its width, with the name
 * of the column as its placeholder. The header has no detail column.
 */
type TableColumn = { bindId: string; name: string; detail?: boolean | null };

/** The labels of the buttons that move a row of a table. */
type MoveLabels = { up: string; down: string };

/** A button of a row of a table. */
type RowButton = 'up' | 'down' | 'remove';

/** An element of a multi selector. The form shows the elements with the same [groupName] under one header. */
type SelectorElement = { text: string; secondaryText?: string | null; groupName?: string | null };

type CheckboxComponent = {
  kind: 'checkbox';
  bindId: string;
  label: string;
  children?: OptionComponent[];
  description?: string | null;
};

/**
 * The value of one option. A list holds strings, or the indexes of the selected elements of a multi selector.
 * The list of a column of a table holds a `null` for a row without a cell in that column.
 */
export type OptionValue = boolean | number | string | (string | null)[] | number[];

export type EditOptionsParams = {
  title: string;
  components: OptionComponent[];
  values: Record<string, unknown>;
  errors?: Record<string, string>;
  /**
   * The message of each string that the server rejects, by `bindId` of a string list or a table column. The form marks
   * each cell that holds such a string. `errors` holds the first of these messages too.
   */
  valueErrors?: Record<string, Record<string, string>>;
  okLabel: string;
  cancelLabel: string;
  addLabel: string;
  removeLabel: string;
  /**
   * The labels of the buttons under a `checkboxList`, see `FormRenderer.checkboxList`.
   * An older server sends none.
   */
  selectAllLabel?: string | null;
  unselectAllLabel?: string | null;
  /** A text under the controls that shows what the values of the form give. The user cannot edit it. */
  preview?: { label: string; text: string } | null;
  /** The id of a form with a preview. The server answers the text of the preview for this id and new values. */
  sessionId?: number | null;
};

/** `values` is absent when the user cancelled the form. */
export type EditOptionsResult = { values?: Record<string, OptionValue> };

/** A message from the webview script to the extension. A form with a preview sends `change` when a value changes. */
export type EditOptionsMessage =
  | { type: 'submit' | 'change'; values: Record<string, OptionValue> }
  | { type: 'cancel' };

/** The message from the extension to the webview script with the new text of the preview. */
export type EditOptionsPreviewMessage = { type: 'preview'; text: string };

/** Narrows a message of the webview, which is external input. */
export function parseEditOptionsMessage(message: unknown): EditOptionsMessage | undefined {
  if (typeof message !== 'object' || message === null) return undefined;
  const { type, values } = message as { type?: unknown; values?: unknown };
  if (type === 'cancel') return { type };
  if ((type !== 'submit' && type !== 'change') || typeof values !== 'object' || values === null)
    return undefined;

  const result: Record<string, OptionValue> = {};
  for (const [bindId, value] of Object.entries(values)) {
    if (isOptionValue(value)) result[bindId] = value;
  }
  return { type, values: result };
}

function isOptionValue(value: unknown): value is OptionValue {
  if (typeof value === 'boolean' || typeof value === 'number' || typeof value === 'string')
    return true;
  if (!Array.isArray(value)) return false;
  return (
    value.every((item) => typeof item === 'string' || item === null) ||
    value.every((item) => typeof item === 'number')
  );
}

export type RenderOptions = {
  /** The nonce of the inline style and script, which the content security policy allows. */
  nonce: string;
};

/**
 * The HTML document of the form.
 *
 * A description is HTML from the server bundles, so it is inserted as it is. The content security policy allows
 * only the inline style and script with [RenderOptions.nonce], so a script or a remote resource in a description
 * does not run.
 */
export function renderEditOptionsHtml(params: EditOptionsParams, options: RenderOptions): string {
  const renderer = new FormRenderer(params);
  const body = renderer.components(params.components);
  const preview = params.preview
    ? `<div class="block-label" id="preview-label">${escapeHtml(params.preview.label)}</div>\n` +
      `<pre class="preview" id="preview" role="note" aria-labelledby="preview-label">${escapeHtml(params.preview.text)}</pre>\n`
    : '';
  const nonce = escapeHtml(options.nonce);
  return `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'nonce-${nonce}'; script-src 'nonce-${nonce}';">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>${escapeHtml(params.title)}</title>
<style nonce="${nonce}">${FORM_STYLE}</style>
</head>
<body>
<h2>${escapeHtml(params.title)}</h2>
<form id="form" novalidate>
${body}
${preview}<div class="buttons">
<button type="submit" class="primary">${escapeHtml(params.okLabel)}</button>
<button type="button" id="cancel" class="secondary">${escapeHtml(params.cancelLabel)}</button>
</div>
</form>
<script nonce="${nonce}">${FORM_SCRIPT}</script>
</body>
</html>`;
}

export function escapeHtml(text: string): string {
  return text
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

/**
 * Renders the components the way `UiDslOptPaneRenderer` lays them out in the IDE: one control per row, a split label
 * around its control, and the children of a checkbox or a radio button indented under it. A clear checkbox or radio
 * button disables its children.
 */
class FormRenderer {
  private nextId = 0;
  /** The `bindId` values of the radio groups that show their error message already. */
  private readonly radioErrors = new Set<string>();

  constructor(private readonly params: EditOptionsParams) {}

  components(components: OptionComponent[]): string {
    return components.map((component) => this.component(component)).join('\n');
  }

  /**
   * Renders a list of checkboxes. Two or more checkboxes get "Select all" and "Unselect all" under them, as
   * `UiDslOptPaneRenderer` does in the IDE. The buttons change only the checkboxes of the list. A checkbox under one of
   * them keeps its state.
   *
   * For example, the buttons of the list `foo()`, `bar()` choose both members, and not "Make abstract" under `foo()`.
   */
  private checkboxList(checkboxes: Omit<CheckboxComponent, 'kind'>[]): string {
    const { selectAllLabel, unselectAllLabel } = this.params;
    const rows = this.checkboxes(checkboxes);
    if (checkboxes.length < 2 || !selectAllLabel || !unselectAllLabel) return rows;
    const buttons =
      `<div class="row">` +
      `<button type="button" class="secondary select-all" data-selected="true">${escapeHtml(selectAllLabel)}</button>` +
      `<button type="button" class="secondary select-all" data-selected="false">${escapeHtml(unselectAllLabel)}</button>` +
      `</div>`;
    return `<div class="checkbox-list">\n${rows}\n${buttons}\n</div>`;
  }

  private checkboxes(checkboxes: Omit<CheckboxComponent, 'kind'>[]): string {
    return checkboxes
      .map((checkbox) => this.checkbox({ ...checkbox, kind: 'checkbox' }))
      .join('\n');
  }

  private component(component: OptionComponent): string {
    switch (component.kind) {
      case 'checkbox':
        return this.checkbox(component);
      case 'string': {
        const id = this.id();
        const width =
          component.width !== undefined && component.width > 0 ? ` size="${component.width}"` : '';
        const input = `<input type="text" id="${id}"${this.bind(component.bindId, 'string')}${width} value="${escapeHtml(this.string(component.bindId))}"${this.invalid(component.bindId)}>`;
        return this.row(
          id,
          component.prefix,
          input,
          component.suffix,
          component.bindId,
          component.description,
        );
      }
      case 'expandableString': {
        const id = this.id();
        const lines = this.string(component.bindId).split(component.separator).join('\n');
        const textarea = `<textarea id="${id}" rows="3"${this.bind(component.bindId, 'expandableString')} data-separator="${escapeHtml(component.separator)}"${this.invalid(component.bindId)}>${escapeHtml(lines)}</textarea>`;
        return this.block(id, component.label, textarea, component.bindId, component.description);
      }
      case 'number': {
        const id = this.id();
        const step = component.integer === false ? 'any' : '1';
        const value = this.params.values[component.bindId];
        const text = typeof value === 'number' ? String(value) : '';
        const input = `<input type="number" id="${id}"${this.bind(component.bindId, 'number')} min="${component.min}" max="${component.max}" step="${step}" value="${escapeHtml(text)}"${this.invalid(component.bindId)}>`;
        return this.row(
          id,
          component.prefix,
          input,
          component.suffix,
          component.bindId,
          component.description,
        );
      }
      case 'dropdown': {
        const id = this.id();
        const selected = this.string(component.bindId);
        const options = component.options
          .map((option) => {
            const attribute = option.key === selected ? ' selected' : '';
            return `<option value="${escapeHtml(option.key)}"${attribute}>${escapeHtml(option.label)}</option>`;
          })
          .join('');
        const select = `<select id="${id}"${this.bind(component.bindId, 'dropdown')}${this.invalid(component.bindId)}>${options}</select>`;
        return this.row(id, component.prefix, select, component.suffix, component.bindId);
      }
      case 'radioButton':
        return this.radioButton(component);
      case 'stringList':
        return this.table(
          component.label,
          [{ bindId: component.bindId, name: '' }],
          component.description,
        );
      case 'table':
        return this.table(
          component.label,
          component.columns,
          component.description,
          component.moveUpLabel && component.moveDownLabel
            ? { up: component.moveUpLabel, down: component.moveDownLabel }
            : undefined,
        );
      case 'multiSelector':
        return this.multiSelector(component);
      case 'group':
        return component.columnLabels
          ? this.grid(component.label, component.columnLabels, component.children)
          : `<fieldset><legend>${escapeHtml(component.label)}</legend>\n${this.components(component.children)}\n</fieldset>`;
      case 'horizontalStack':
        return `<div class="stack">\n${this.components(component.children)}\n</div>`;
      case 'separator':
        return component.label
          ? `<div class="separator"><span>${escapeHtml(component.label)}</span></div>`
          : '<hr>';
      case 'settingLink':
        // The client cannot open the settings of the IDE, so the link is plain text.
        return `<div class="row">${escapeHtml(component.label)}</div>`;
      case 'tabSet':
        return this.tabSet(component.tabs);
      case 'checkboxList':
        return this.checkboxList(component.checkboxes);
      case 'checkboxPanel':
        return this.checkboxes(component.checkboxes);
    }
  }

  /**
   * Renders a group with column labels as a grid: a table of controls. Each horizontal stack of the group is a row,
   * and its children are the cells, so a narrow form keeps the controls of a row together. The label of the group
   * stands above the first column. A checkbox without a label is only its box. Its name for a screen reader is the
   * label of its column and the label of the first checkbox of its row.
   */
  private grid(label: string, columnLabels: string[], children: OptionComponent[]): string {
    const labels = [label, ...columnLabels];
    const header = labels.map(
      (text) => `<div class="grid-cell grid-label">${escapeHtml(text)}</div>`,
    );
    const rows = children.map((child) => {
      const cells = child.kind === 'horizontalStack' ? child.children : [child];
      const first = cells[0];
      const rowName = first?.kind === 'checkbox' ? first.label : '';
      return cells.map(
        (cell, column) =>
          `<div class="grid-cell">\n${this.cell(cell, labels[column], rowName)}\n</div>`,
      );
    });
    const lines = [header, ...rows].map(
      (cells) => `<div class="grid-row">\n${cells.join('\n')}\n</div>`,
    );
    return `<div class="grid" role="group" aria-label="${escapeHtml(label)}">\n${lines.join('\n')}\n</div>`;
  }

  private cell(
    component: OptionComponent,
    columnLabel: string | undefined,
    rowName: string,
  ): string {
    const bare =
      component.kind === 'checkbox' && component.label === '' && columnLabel !== undefined;
    if (!bare) return this.component(component);
    return this.checkbox(component, rowName === '' ? columnLabel : `${columnLabel}: ${rowName}`);
  }

  /** Renders a checkbox. With [name], the checkbox has no label beside it, and [name] is its name for a screen reader. */
  private checkbox(component: CheckboxComponent, name?: string): string {
    const id = this.id();
    const checked = this.params.values[component.bindId] === true ? ' checked' : '';
    const label =
      name === undefined ? `<label for="${id}">${escapeHtml(component.label)}</label>` : '';
    const ariaLabel = name === undefined ? '' : ` aria-label="${escapeHtml(name)}"`;
    const lines = [
      `<div class="row"><input type="checkbox" id="${id}"${this.bind(component.bindId, 'checkbox')}${checked}${ariaLabel}>` +
        `${label}${this.help(component.description)}</div>`,
      this.error(component.bindId),
    ];
    const children = component.children ?? [];
    if (children.length > 0) {
      lines.push(
        `<div class="children" data-parent="${id}">\n${this.components(children)}\n</div>`,
      );
    }
    return lines.filter((line) => line !== '').join('\n');
  }

  /** Renders a radio button. The radio group shows its error message once, under its first radio button. */
  private radioButton(component: Extract<OptionComponent, { kind: 'radioButton' }>): string {
    const id = this.id();
    const checked = this.params.values[component.bindId] === component.key ? ' checked' : '';
    const firstOfGroup = !this.radioErrors.has(component.bindId);
    this.radioErrors.add(component.bindId);
    const lines = [
      `<div class="row"><input type="radio" id="${id}" name="${escapeHtml(component.bindId)}" value="${escapeHtml(component.key)}"` +
        `${this.bind(component.bindId, 'radioButton')}${checked}><label for="${id}">${escapeHtml(component.label)}</label>` +
        `${this.help(component.description)}</div>`,
      firstOfGroup ? this.error(component.bindId) : '',
    ];
    const children = component.children ?? [];
    if (children.length > 0) {
      lines.push(
        `<div class="children" data-parent="${id}">\n${this.components(children)}\n</div>`,
      );
    }
    return lines.filter((line) => line !== '').join('\n');
  }

  private table(
    label: string,
    columns: TableColumn[],
    description?: string | null,
    moveLabels?: MoveLabels,
  ): string {
    const cells = columns.map((column) => this.cells(column.bindId));
    const rowCount = Math.max(0, ...cells.map((list) => list.length));
    const main = columns.filter((column) => !column.detail);
    const detailed = main.length < columns.length;
    // A table with a row order or with a detail column is compact: an input can be narrow, and the hidden buttons give
    // the header the columns of a row. Each other table keeps its look.
    const compact = detailed || moveLabels !== undefined;
    const classes = `table${compact ? ' compact' : ''}${detailed ? ' detailed' : ''}`;
    const headerEnd = compact
      ? this.rowButtons(moveLabels, ['up', 'down', 'remove'])
      : '<span></span>';
    const header = main.some((column) => column.name !== '')
      ? `<div class="table-row header">${main.map((column) => `<span>${escapeHtml(column.name)}</span>`).join('')}${headerEnd}</div>`
      : '';
    const rows: string[] = [];
    for (let row = 0; row < rowCount; row++) {
      const disabled: RowButton[] = [];
      if (row === 0) disabled.push('up');
      if (row === rowCount - 1) disabled.push('down');
      rows.push(
        this.tableRow(
          columns,
          cells.map((list) => (row < list.length ? list[row] : '')),
          moveLabels,
          disabled,
        ),
      );
    }
    const bindIds = escapeHtml(JSON.stringify(columns.map((column) => column.bindId)));
    const errors = columns.map((column) => this.error(column.bindId)).filter((line) => line !== '');
    return [
      label !== '' ? `<div class="block-label">${escapeHtml(label)}</div>` : '',
      `<div class="${classes}" data-kind="table" data-columns="${bindIds}">`,
      header,
      `<div class="table-rows">${rows.join('')}</div>`,
      `<template>${this.tableRow(
        columns,
        columns.map(() => ''),
        moveLabels,
      )}</template>`,
      `<button type="button" class="secondary add-row">${escapeHtml(this.params.addLabel)}</button>`,
      '</div>',
      this.description(description),
      ...errors,
    ]
      .filter((line) => line !== '')
      .join('\n');
  }

  /**
   * Renders a row: the cell of each column in the order of the columns, and then the buttons of the row. In a table
   * with a detail column, the cells are a grid, so the detail cell gets the width of the first column.
   */
  private tableRow(
    columns: TableColumn[],
    cells: (string | null)[],
    moveLabels?: MoveLabels,
    disabled: RowButton[] = [],
  ): string {
    const inputs = cells.map((cell, index) => this.tableCell(columns[index], cell)).join('');
    const content = columns.some((column) => column.detail)
      ? `<div class="cells">${inputs}</div>`
      : inputs;
    return `<div class="table-row">${content}${this.rowButtons(moveLabels, disabled)}</div>`;
  }

  /**
   * Renders a cell. A `null` cell gets an empty place of the width of an input, so the columns stay in line.
   *
   * The style puts a detail cell under the first cell of its row, and a `null` detail cell takes no place. The cell
   * stays at the place of its column in the row, because the script reads the cells of a row in their order.
   */
  private tableCell(column: TableColumn, cell: string | null): string {
    if (cell === null) {
      return column.detail
        ? '<span class="no-cell" hidden></span>'
        : '<span class="no-cell"></span>';
    }

    const message = this.valueError(column.bindId, cell);
    const classes = [column.detail ? 'detail' : '', message !== undefined ? 'invalid' : ''].filter(
      (name) => name !== '',
    );
    const classAttribute = classes.length > 0 ? ` class="${classes.join(' ')}"` : '';
    const invalid =
      message !== undefined ? ` title="${escapeHtml(message)}" aria-invalid="true"` : '';
    const name = escapeHtml(column.name);
    const detail = column.detail ? ` placeholder="${name}" aria-label="${name}"` : '';
    return `<input type="text"${classAttribute} value="${escapeHtml(cell)}"${detail}${invalid}>`;
  }

  /** The message of the server for [value] in the list of [bindId], or `undefined` when the server accepts it. */
  private valueError(bindId: string, value: string): string | undefined {
    const messages = this.params.valueErrors?.[bindId];
    return messages !== undefined && Object.hasOwn(messages, value) ? messages[value] : undefined;
  }

  /**
   * The buttons of a row: the buttons that move it, when the order of the rows has a meaning, and the Remove button.
   * The first row cannot move up and the last row cannot move down, so these buttons are [disabled]. The script of
   * the webview keeps them so when the rows change.
   */
  private rowButtons(moveLabels?: MoveLabels, disabled: RowButton[] = []): string {
    const state = (button: RowButton) => (disabled.includes(button) ? ' disabled' : '');
    const move = (direction: 'up' | 'down', arrow: string, label: string) =>
      `<button type="button" class="secondary move-row" data-move="${direction}" title="${escapeHtml(label)}" aria-label="${escapeHtml(label)}"${state(direction)}>${arrow}</button>`;
    const moves = moveLabels
      ? move('up', '\u2191', moveLabels.up) + move('down', '\u2193', moveLabels.down)
      : '';
    return `${moves}<button type="button" class="secondary remove-row"${state('remove')}>${escapeHtml(this.params.removeLabel)}</button>`;
  }

  /**
   * Renders a list box, as the list of `MultiSelector` in the IDE. The size is two rows at least, because a select of one
   * row is a dropdown. An option holds only text, so the secondary text follows the text in parentheses.
   *
   * The elements of a named group go into an `optgroup` with the name as its header, as the IDE shows them under a
   * separator. The elements without a group name have no header. The value of an option is the index of its element,
   * so the order of the groups does not change the value.
   *
   * The label stands above the list box, as the label of a table.
   */
  private multiSelector(component: Extract<OptionComponent, { kind: 'multiSelector' }>): string {
    const selected = new Set(this.list(component.bindId).map(Number));
    const option = ({ element, index }: { element: SelectorElement; index: number }): string => {
      const attribute = selected.has(index) ? ' selected' : '';
      const text = element.secondaryText
        ? `${element.text} (${element.secondaryText})`
        : element.text;
      return `<option value="${index}"${attribute}>${escapeHtml(text)}</option>`;
    };
    const indexed = component.elements.map((element, index) => ({ element, index }));
    const groups = groupByName(indexed);
    const options =
      groups === undefined
        ? indexed.map(option)
        : groups.map(({ name, members }) => {
            const items = members.map(option).join('');
            return name === undefined
              ? items
              : `<optgroup label="${escapeHtml(name)}">${items}</optgroup>`;
          });
    const headerCount = groups?.filter((group) => group.name !== undefined).length ?? 0;
    const size = Math.min(Math.max(component.elements.length + headerCount, 2), 10);
    const multiple = component.multiple ? ' multiple' : '';
    return [
      component.label ? `<div class="block-label">${escapeHtml(component.label)}</div>` : '',
      `<select class="selector" size="${size}"${multiple}${this.bind(component.bindId, 'multiSelector')}${this.invalid(component.bindId)}>${options.join('')}</select>`,
      this.error(component.bindId),
    ]
      .filter((line) => line !== '')
      .join('\n');
  }

  private tabSet(tabs: { label: string; children: OptionComponent[] }[]): string {
    const headers = tabs
      .map((tab, index) => {
        const selected = index === 0 ? ' selected' : '';
        return `<button type="button" class="tab${selected}" data-tab="${index}">${escapeHtml(tab.label)}</button>`;
      })
      .join('');
    const panels = tabs
      .map((tab, index) => {
        const hidden = index === 0 ? '' : ' hidden';
        return `<div class="tab-panel" data-tab-panel="${index}"${hidden}>\n${this.components(tab.children)}\n</div>`;
      })
      .join('\n');
    return `<div class="tab-set">\n<div class="tab-headers">${headers}</div>\n${panels}\n</div>`;
  }

  private row(
    id: string,
    prefix: string,
    control: string,
    suffix: string,
    bindId: string,
    description?: string | null,
  ): string {
    const label = prefix.trim() !== '' ? `<label for="${id}">${escapeHtml(prefix)}</label>` : '';
    const after = suffix.trim() !== '' ? `<span>${escapeHtml(suffix)}</span>` : '';
    return [
      `<div class="row">${label}${control}${after}${this.help(description)}</div>`,
      this.error(bindId),
    ]
      .filter((line) => line !== '')
      .join('\n');
  }

  private block(
    id: string,
    label: string,
    control: string,
    bindId: string,
    description?: string | null,
  ): string {
    const header =
      label !== '' ? `<label class="block-label" for="${id}">${escapeHtml(label)}</label>` : '';
    return [header, control, this.description(description), this.error(bindId)]
      .filter((line) => line !== '')
      .join('\n');
  }

  private description(description?: string | null): string {
    return description ? `<div class="description">${description}</div>` : '';
  }

  /**
   * Renders the description of a checkbox, a radio button, a string or a number as a "?" sign at the end of its row, as
   * the context help of `UiDslOptPaneRenderer` in the IDE. The description shows on hover and on focus, so the keyboard
   * reaches it too. It opens under the start of the row and is not wider than the form, so a wide table wraps its text. For example, the table of the type comparison of the equals() and hashCode() form opens only on
   * the "?" sign beside "instanceof expression".
   */
  private help(description?: string | null): string {
    if (!description) return '';
    const id = this.id();
    return (
      `<span class="help" tabindex="0" aria-describedby="${id}">?` +
      `<div class="help-popup" id="${id}" role="tooltip">${description}</div></span>`
    );
  }

  private error(bindId: string): string {
    const message = this.params.errors?.[bindId];
    return message ? `<div class="error">${escapeHtml(message)}</div>` : '';
  }

  private invalid(bindId: string): string {
    return this.params.errors?.[bindId] ? ' class="invalid"' : '';
  }

  private bind(bindId: string, kind: string): string {
    return ` data-bind="${escapeHtml(bindId)}" data-kind="${kind}"`;
  }

  private string(bindId: string): string {
    const value = this.params.values[bindId];
    return typeof value === 'string' ? value : '';
  }

  private list(bindId: string): string[] {
    const value = this.params.values[bindId];
    return Array.isArray(value) ? value.map(String) : [];
  }

  /** The cells of a column of a table. */
  private cells(bindId: string): (string | null)[] {
    const value = this.params.values[bindId];
    return Array.isArray(value) ? value.map((cell) => (cell === null ? null : String(cell))) : [];
  }

  private id(): string {
    return `c${this.nextId++}`;
  }
}

/**
 * Groups the elements of a multi selector by their group name, as `UiDslOptPaneRenderer` does in the IDE. The groups keep
 * the order of the first element of each group, and each group keeps the order of its elements. The elements without a
 * group name are a group with the `undefined` name.
 *
 * @returns the groups, or `undefined` if all elements are in one group
 */
function groupByName<T extends { element: SelectorElement }>(
  items: T[],
): { name: string | undefined; members: T[] }[] | undefined {
  const groups = new Map<string | undefined, T[]>();
  for (const item of items) {
    const name = item.element.groupName ?? undefined;
    const members = groups.get(name);
    if (members === undefined) groups.set(name, [item]);
    else members.push(item);
  }
  if (groups.size < 2) return undefined;
  return [...groups].map(([name, members]) => ({ name, members }));
}

const FORM_STYLE = `
body { font-family: var(--vscode-font-family); font-size: var(--vscode-font-size); color: var(--vscode-foreground); padding: 0 20px 20px; }
h2 { font-weight: 600; }
.row { position: relative; display: flex; align-items: center; gap: 6px; margin: 6px 0; flex-wrap: wrap; }
.stack { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.children { margin-left: 24px; }
.disabled { opacity: 0.5; }
input[type="text"], input[type="number"], textarea, select {
  background: var(--vscode-input-background); color: var(--vscode-input-foreground);
  border: 1px solid var(--vscode-input-border, transparent); padding: 3px 6px; font-family: inherit; font-size: inherit;
}
input[type="text"]:not([size]) { min-width: 300px; }
.row > input[type="text"]:not([size]) { flex: 1 1 120px; min-width: 120px; max-width: 300px; }
textarea { width: 100%; max-width: 600px; box-sizing: border-box; }
input:focus, textarea:focus, select:focus { outline: 1px solid var(--vscode-focusBorder); outline-offset: -1px; }
input[type="checkbox"]:focus, input[type="radio"]:focus { outline-offset: 2px; }
button:focus-visible { outline: 1px solid var(--vscode-focusBorder); outline-offset: 2px; }
select.selector { display: block; min-width: 300px; max-width: 600px; margin: 6px 0; padding: 0; }
select.selector option { padding: 2px 6px; }
select.selector optgroup { color: var(--vscode-descriptionForeground); font-style: normal; font-weight: 600; padding: 4px 6px 0; }
select.selector optgroup option { color: var(--vscode-input-foreground); font-weight: normal; padding-left: 18px; }
select.selector option:checked { background: var(--vscode-list-inactiveSelectionBackground); color: var(--vscode-list-inactiveSelectionForeground, inherit); }
select.selector:focus option:checked { background: var(--vscode-list-activeSelectionBackground); color: var(--vscode-list-activeSelectionForeground); }
.invalid { border-color: var(--vscode-inputValidation-errorBorder); }
.error { color: var(--vscode-errorForeground); margin: 2px 0 6px; }
.description { color: var(--vscode-descriptionForeground); margin: 2px 0 6px; max-width: 600px; }
.description code, .help-popup code { font-family: var(--vscode-editor-font-family); }
.help {
  display: inline-flex; align-items: center; justify-content: center; width: 14px; height: 14px;
  border: 1px solid var(--vscode-descriptionForeground); border-radius: 50%; color: var(--vscode-descriptionForeground);
  font-size: 10px; cursor: help;
}
.help:focus-visible { outline: 1px solid var(--vscode-focusBorder); outline-offset: 2px; }
.help-popup {
  display: none; position: absolute; left: 0; top: 100%; z-index: 10; width: max-content; max-width: min(600px, calc(100vw - 80px));
  padding: 6px 8px; background: var(--vscode-editorHoverWidget-background); color: var(--vscode-editorHoverWidget-foreground);
  border: 1px solid var(--vscode-editorHoverWidget-border); font-size: var(--vscode-font-size); cursor: auto;
}
.help:hover .help-popup, .help:focus .help-popup { display: block; }
.help-popup table { border-collapse: collapse; }
.help-popup th, .help-popup td { padding: 2px 8px; vertical-align: top; }
.block-label { display: block; margin: 8px 0 4px; }
fieldset { border: none; padding: 0; margin: 12px 0; }
legend { font-weight: 600; padding: 0; margin-bottom: 4px; }
fieldset > :not(legend) { margin-left: 12px; }
.grid { display: table; margin: 12px 0; border-collapse: collapse; }
.grid-row { display: table-row; }
.grid-cell { display: table-cell; vertical-align: top; padding: 0; }
.grid-cell:not(:first-child) { padding-left: 12px; white-space: nowrap; }
.grid-cell > .row { margin: 3px 0; flex-wrap: nowrap; align-items: flex-start; }
.grid-cell > .row > input { flex: none; }
.grid-label { font-weight: 600; padding-bottom: 4px; }
hr { border: none; border-top: 1px solid var(--vscode-panel-border); margin: 12px 0; }
.separator { display: flex; align-items: center; gap: 8px; margin: 12px 0; color: var(--vscode-descriptionForeground); }
.separator::after { content: ""; flex: 1; border-top: 1px solid var(--vscode-panel-border); }
.table-row { display: flex; gap: 4px; margin: 2px 0; }
.table-row.header span { flex: 1; font-weight: 600; }
.table-row input { flex: 1; min-width: 120px; }
.compact .table-row.header span { min-width: 80px; padding: 0 7px; }
.compact .table-row.header button { visibility: hidden; height: 0; padding-top: 0; padding-bottom: 0; }
.compact .table-row input[type="text"] { min-width: 80px; }
.table-row .move-row { padding: 4px 8px; }
.table-row .move-row:disabled:hover { background: var(--vscode-button-secondaryBackground); }
.table-row .no-cell { flex: 1; min-width: 80px; padding: 0 7px; }
.detailed .table-row { align-items: flex-start; }
.detailed .table-rows .table-row + .table-row { margin-top: 6px; }
.table-row .cells { flex: 1; display: grid; grid-auto-columns: minmax(80px, 1fr); gap: 2px 4px; }
.table-row .cells > * { grid-row: 1; }
.table-row .cells > input[type="text"] { box-sizing: border-box; width: 100%; }
.table-row .cells > input[type="text"].detail { grid-row: 2; grid-column: 1; }
.table-row input.detail::placeholder { color: var(--vscode-input-placeholderForeground); }
.preview { font-family: var(--vscode-editor-font-family); font-size: var(--vscode-editor-font-size); background: var(--vscode-textCodeBlock-background); margin: 0; padding: 6px 8px; white-space: pre-wrap; overflow-wrap: anywhere; }
.tab-headers { display: flex; gap: 2px; border-bottom: 1px solid var(--vscode-panel-border); margin: 8px 0; }
.tab { background: none; color: var(--vscode-foreground); border: none; border-bottom: 2px solid transparent; padding: 4px 10px; cursor: pointer; }
.tab.selected { border-bottom-color: var(--vscode-focusBorder); }
button.primary, button.secondary { border: none; padding: 4px 12px; cursor: pointer; font-family: inherit; font-size: inherit; }
button.primary { background: var(--vscode-button-background); color: var(--vscode-button-foreground); }
button.primary:hover { background: var(--vscode-button-hoverBackground); }
button.secondary { background: var(--vscode-button-secondaryBackground); color: var(--vscode-button-secondaryForeground); }
button.secondary:hover { background: var(--vscode-button-secondaryHoverBackground); }
button:disabled { opacity: 0.5; cursor: default; }
.buttons { display: flex; gap: 8px; margin-top: 20px; }
`;

/**
 * The script of the webview. It enables the children of a checked checkbox or radio button, edits the rows of a table,
 * switches the tabs, and posts the values on a submit. In a form with a preview, it also posts the values when one
 * changes, and it shows the text that the extension answers. It is plain JavaScript in a string, because the webview
 * loads no module.
 */
const FORM_SCRIPT = `
(() => {
  const vscode = acquireVsCodeApi();
  const form = document.getElementById('form');

  const updateEnabled = () => {
    for (const children of form.querySelectorAll('.children')) {
      const parent = document.getElementById(children.dataset.parent);
      const enabled = parent.checked && !parent.disabled;
      children.classList.toggle('disabled', !enabled);
      for (const control of children.querySelectorAll('input, select, textarea, button')) control.disabled = !enabled;
    }
    updateMoveButtons();
  };

  // The first row of a table cannot move up, and the last row cannot move down.
  const updateMoveButtons = () => {
    for (const button of form.querySelectorAll('.table-rows .move-row')) {
      const row = button.closest('.table-row');
      const neighbour = button.dataset.move === 'up' ? row.previousElementSibling : row.nextElementSibling;
      const enabled = row.closest('.children')?.classList.contains('disabled') !== true;
      button.disabled = !enabled || neighbour === null;
    }
  };

  const tableValues = (table) => {
    const columns = JSON.parse(table.dataset.columns);
    const result = columns.map(() => []);
    for (const row of table.querySelectorAll('.table-rows .table-row')) {
      const cells = [...row.querySelectorAll('input, .no-cell')].map((cell) => cell.tagName === 'INPUT' ? cell.value : null);
      if (cells.every((cell) => cell === null || cell.trim() === '')) continue;
      cells.forEach((cell, index) => result[index].push(cell));
    }
    return columns.map((bindId, index) => [bindId, result[index]]);
  };

  const collect = () => {
    const values = {};
    for (const control of form.querySelectorAll('[data-bind]')) {
      const bindId = control.dataset.bind;
      switch (control.dataset.kind) {
        case 'checkbox': values[bindId] = control.checked; break;
        case 'radioButton': if (control.checked) values[bindId] = control.value; break;
        case 'string': case 'dropdown': values[bindId] = control.value; break;
        case 'expandableString': values[bindId] = control.value.split('\\n').join(control.dataset.separator); break;
        case 'number': {
          const number = Number(control.value);
          values[bindId] = control.value.trim() !== '' && Number.isFinite(number) ? number : control.value;
          break;
        }
        case 'multiSelector':
          values[bindId] = [...control.selectedOptions].map((option) => Number(option.value));
          break;
      }
    }
    for (const table of form.querySelectorAll('[data-kind="table"]')) {
      for (const [bindId, cells] of tableValues(table)) values[bindId] = cells;
    }
    return values;
  };

  form.addEventListener('change', (event) => {
    if (event.target.type === 'checkbox' || event.target.type === 'radio') updateEnabled();
  });
  // The server rejected the old value of a marked cell. The cell keeps no mark for a value that the user changed.
  form.addEventListener('input', (event) => {
    const cell = event.target;
    if (!cell.matches('.table-row input.invalid')) return;
    cell.classList.remove('invalid');
    cell.removeAttribute('title');
    cell.removeAttribute('aria-invalid');
  });
  form.addEventListener('click', (event) => {
    const target = event.target;
    if (target.classList.contains('add-row')) {
      const table = target.closest('.table');
      const row = table.querySelector('template').content.firstElementChild.cloneNode(true);
      table.querySelector('.table-rows').appendChild(row);
      updateMoveButtons();
      row.querySelector('input').focus();
    } else if (target.classList.contains('remove-row')) {
      target.closest('.table-row').remove();
      updateMoveButtons();
    } else if (target.classList.contains('move-row')) {
      const row = target.closest('.table-row');
      if (target.dataset.move === 'up') row.previousElementSibling?.before(row);
      else row.nextElementSibling?.after(row);
      updateMoveButtons();
      // A row at the edge of the table has its other move button for the focus.
      (target.disabled ? row.querySelector('.move-row:not(:disabled)') : target)?.focus();
    } else if (target.classList.contains('select-all')) {
      // Only the checkboxes of the list itself: a checkbox under one of them keeps its state.
      const selected = target.dataset.selected === 'true';
      for (const box of target.closest('.checkbox-list').querySelectorAll(':scope > .row > input[type="checkbox"]')) {
        if (box.checked === selected) continue;
        box.checked = selected;
        box.dispatchEvent(new Event('change', { bubbles: true }));
      }
    } else if (target.classList.contains('tab')) {
      const tabSet = target.closest('.tab-set');
      for (const tab of tabSet.querySelectorAll(':scope > .tab-headers > .tab')) tab.classList.toggle('selected', tab === target);
      for (const panel of tabSet.querySelectorAll(':scope > .tab-panel')) panel.hidden = panel.dataset.tabPanel !== target.dataset.tab;
    }
  });
  form.addEventListener('submit', (event) => {
    event.preventDefault();
    vscode.postMessage({ type: 'submit', values: collect() });
  });
  document.getElementById('cancel').addEventListener('click', () => vscode.postMessage({ type: 'cancel' }));

  const preview = document.getElementById('preview');
  if (preview) {
    // The user types faster than the server answers, so only a pause in the changes asks for a new text.
    let timer;
    const changed = () => {
      clearTimeout(timer);
      timer = setTimeout(() => vscode.postMessage({ type: 'change', values: collect() }), 150);
    };
    form.addEventListener('input', changed);
    form.addEventListener('change', changed);
    // The button of a removed row is not in its table anymore, so its class tells that the rows changed.
    form.addEventListener('click', (event) => {
      if (event.target.matches('.add-row, .remove-row, .move-row')) changed();
    });
    window.addEventListener('message', (event) => {
      if (event.data?.type === 'preview' && typeof event.data.text === 'string') preview.textContent = event.data.text;
    });
  }
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') vscode.postMessage({ type: 'cancel' });
  });

  updateEnabled();
  const first = form.querySelector('.invalid') ?? form.querySelector('input, select, textarea');
  first?.focus();
})();
`;
