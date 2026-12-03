const path = '/titles';
const maxNameLength = 24;

export function openTitles({ node, append, button, field, modal, feedback, shell, channel, icon, api }) {
  const main = shell('Danh hiệu', 'titles');
  const notices = feedback(main);
  main.append(node('p', 'Danh hiệu mới hiện trên app từ bản 1.0.28 mà không cần cập nhật. Người chơi chỉ có danh hiệu khi được trao (ví dụ mốc sự kiện thẻ). Danh hiệu có sẵn chỉ xem, không sửa.',
    { class: 'muted' }));
  const create = button('Thêm danh hiệu', () => editTitle(null, create), { class: 'primary', disabled: '' });
  const custom = node('div', null, { class: 'title-list' });
  const builtIn = node('div', null, { class: 'title-grid' });
  const customCount = node('span', null, { class: 'title-count' });
  const builtInCount = node('span', null, { class: 'title-count' });
  const request = channel();
  main.append(append(node('div', null, { class: 'toolbar' }), create),
    append(node('section', null, { class: 'title-section', 'aria-labelledby': 'titles-custom' }),
      append(node('h2', 'Danh hiệu do admin tạo', { id: 'titles-custom' }), customCount), custom),
    append(node('section', null, { class: 'title-section', 'aria-labelledby': 'titles-built-in' }),
      append(node('h2', 'Danh hiệu có sẵn', { id: 'titles-built-in' }), builtInCount),
      node('p', 'Có sẵn trong app, chỉ xem.', { class: 'muted title-section-note' }), builtIn));

  /** Chip như thẻ danh hiệu trong app: ngôi sao + tên tiếng Việt. */
  function chip(title) {
    return append(node('span', null, { class: 'title-chip' }), icon('star'), node('span', title.nameVi));
  }

  function nameBlock(title) {
    return append(node('div', null, { class: 'title-name' }), chip(title),
      append(node('span', null, { class: 'title-meta' }), node('span', title.nameEn, { lang: 'en' }), node('code', title.id)));
  }

  async function load(message = '', focusId = null) {
    const task = request();
    create.disabled = true;
    notices.clear();
    notices.status.textContent = 'Đang tải danh hiệu…';
    try {
      const titles = await api(path, task);
      if (!task.current()) return;
      const customRows = titles.filter(item => !item.builtIn).map(item => {
        const title = item.definition;
        const edit = button('Sửa', () => editTitle(item, edit), { class: 'title-edit', 'aria-label': `Sửa ${title.nameVi}` });
        edit.prepend(icon('edit'));
        edit.dataset.titleId = title.id;
        return append(node('article', null, { class: 'title-row' }), nameBlock(title), edit);
      });
      const builtInRows = titles.filter(item => item.builtIn).map(item =>
        append(node('article', null, { class: 'title-card' }), nameBlock(item.definition)));
      customCount.textContent = String(customRows.length);
      builtInCount.textContent = String(builtInRows.length);
      custom.replaceChildren(...customRows);
      if (!customRows.length) custom.append(node('p', 'Chưa có danh hiệu do admin tạo.', { class: 'muted' }));
      builtIn.replaceChildren(...builtInRows);
      notices.status.textContent = message;
      if (focusId) custom.querySelector(`button[data-title-id="${CSS.escape(focusId)}"]`)?.focus();
    } catch (error) {
      if (task.current()) notices.fail(error);
    } finally {
      if (task.current()) create.disabled = false;
    }
  }

  function editTitle(item, opener) {
    const title = item?.definition;
    const surface = modal(title ? 'Sửa danh hiệu' : 'Thêm danh hiệu', opener);
    const form = node('form', null, { class: 'stack' });
    if (title) form.append(node('code', title.id));
    const id = title ? null : field(form, 'Mã danh hiệu', 'title-id', 'text', {
      required: '', maxlength: '32', pattern: 'title_[a-z0-9]+(_[a-z0-9]+)*',
      'aria-describedby': 'title-id-help', autocapitalize: 'none', spellcheck: 'false',
    });
    if (id) form.append(node('p', 'Ví dụ title_noel_2026. Không đổi được sau khi tạo.',
      { id: 'title-id-help', class: 'muted frame-field-help' }));
    const names = node('div', null, { class: 'gift-field-pair' });
    form.append(names);
    const limit = String(maxNameLength);
    const nameVi = field(names, 'Tên tiếng Việt', 'title-name-vi', 'text', { required: '', maxlength: limit });
    const nameEn = field(names, 'Tên tiếng Anh', 'title-name-en', 'text', { required: '', maxlength: limit });
    form.append(node('p', `Tối đa ${maxNameLength} ký tự. Ngôn ngữ khác dùng tên tiếng Anh.`, { class: 'muted frame-field-help' }));
    nameVi.value = title?.nameVi ?? '';
    nameEn.value = title?.nameEn ?? '';
    const reason = field(form, 'Lý do thay đổi', 'title-reason', 'text', { required: '', maxlength: '500' });
    const submit = node('button', 'Lưu danh hiệu', { type: 'submit', class: 'primary' });
    const errors = feedback(form);
    form.append(append(node('div', null, { class: 'toolbar' }), submit, surface.cancel));
    surface.dialog.append(form);
    surface.show(id ?? nameVi);

    form.addEventListener('submit', async event => {
      event.preventDefault();
      if (submit.disabled) return;
      const titleId = title?.id ?? id.value.trim();
      const task = channel()();
      submit.disabled = true;
      surface.pending(true);
      errors.clear();
      errors.status.textContent = 'Đang lưu danh hiệu…';
      try {
        await api(`${path}/${encodeURIComponent(titleId)}`, task, {
          nameVi: nameVi.value.trim(), nameEn: nameEn.value.trim(), reason: reason.value.trim(),
          version: item?.version ?? null,
        }, 'PUT');
        if (!task.current()) return;
        surface.finish();
        await load('Đã lưu danh hiệu.', titleId);
      } catch (error) {
        if (!task.current()) return;
        if (error.status === 409) {
          errors.fail(new Error('Mã danh hiệu đã tồn tại hoặc danh hiệu đã thay đổi. Đóng hộp thoại để tải dữ liệu mới.'), true);
          surface.dialog.addEventListener('close', () => load(), { once: true });
        } else if (error.status === 400) {
          errors.fail(new Error('Kiểm tra mã (title_…, không trùng danh hiệu có sẵn), tên 1–24 ký tự và lý do.'), true);
        } else {
          errors.fail(error, true);
        }
      } finally {
        submit.disabled = false;
        if (surface.dialog.open) surface.pending(false);
      }
    });
  }

  load();
}
