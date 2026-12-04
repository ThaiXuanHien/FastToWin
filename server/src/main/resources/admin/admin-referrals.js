const path = '/referrals/settings';

/** Friend invite rewards (issue #187): one settings form; only the Owner saves. */
export function openReferrals({ node, append, field, feedback, shell, channel, api, amount, canEdit }) {
  const main = shell('Mời bạn bè', 'referrals');
  main.append(node('p', 'Người mới nhập mã mời trong 7 ngày đầu, chơi đủ 3 trận thường hoặc xếp hạng và xác minh email thì cả hai nhận quà. ' +
    'Thay đổi chỉ áp dụng cho lượt hoàn thành sau khi lưu.', { class: 'muted' }));
  const notices = feedback(main);
  const form = node('form', null, { class: 'stack referral-settings', novalidate: '' });
  const enabled = field(form, 'Bật mời bạn có thưởng (tắt thì không nhận mã mới; lượt đang chơi vẫn được trả)', 'referral-enabled', 'checkbox');
  const inviter = node('fieldset', null, { class: 'gift-field-pair' });
  inviter.append(node('legend', 'Quà cho người mời (mỗi lượt)'));
  const inviterGold = field(inviter, 'Vàng', 'referral-inviter-gold', 'number', { min: '0', max: '100000', step: '1', required: '' });
  const inviterGems = field(inviter, 'Gem', 'referral-inviter-gems', 'number', { min: '0', max: '10000', step: '1', required: '' });
  const invitee = node('fieldset', null, { class: 'gift-field-pair' });
  invitee.append(node('legend', 'Quà cho người mới'));
  const newGold = field(invitee, 'Vàng', 'referral-new-gold', 'number', { min: '0', max: '100000', step: '1', required: '' });
  const newGems = field(invitee, 'Gem', 'referral-new-gems', 'number', { min: '0', max: '10000', step: '1', required: '' });
  form.append(inviter, invitee);
  const limit = field(form, 'Số lượt có thưởng tối đa của một người mời mỗi tháng (giờ Việt Nam)', 'referral-limit', 'number',
    { min: '0', max: '100', step: '1', required: '' });
  const reason = field(form, 'Lý do thay đổi', 'referral-reason', 'text', { required: '', maxlength: '500' });
  const meta = node('p', '', { class: 'muted' });
  const submit = node('button', 'Lưu cấu hình', { type: 'submit', class: 'primary' });
  const errors = feedback(form);
  form.append(meta, append(node('div', null, { class: 'toolbar' }), submit));
  main.append(form);
  const inputs = [enabled, inviterGold, inviterGems, newGold, newGems, limit, reason];
  let version = 0;

  function show(settings) {
    version = settings.version;
    enabled.checked = settings.enabled;
    inviterGold.value = String(settings.inviterGold);
    inviterGems.value = String(settings.inviterGems);
    newGold.value = String(settings.newPlayerGold);
    newGems.value = String(settings.newPlayerGems);
    limit.value = String(settings.monthlyLimit);
    reason.value = '';
    meta.textContent = `Phiên bản ${settings.version} · cập nhật ${new Date(settings.updatedAtEpochMillis).toLocaleString('vi-VN')} · ` +
      `người mời tối đa ${amount(settings.inviterGold * settings.monthlyLimit)} Vàng/tháng`;
    for (const input of inputs) input.disabled = !canEdit;
    submit.hidden = !canEdit;
    reason.closest('.field').hidden = !canEdit;
  }

  function whole(input, max) {
    const value = Number(input.value);
    return Number.isInteger(value) && value >= 0 && value <= max ? value : null;
  }

  async function load(message = '') {
    const task = channel()();
    notices.clear();
    notices.status.textContent = 'Đang tải cấu hình…';
    try {
      const settings = await api(path, task);
      if (!task.current()) return;
      show(settings);
      notices.status.textContent = message;
    } catch (error) {
      if (task.current()) notices.fail(error);
    }
  }

  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (submit.disabled) return;
    const values = {
      inviterGold: whole(inviterGold, 100000), inviterGems: whole(inviterGems, 10000),
      newPlayerGold: whole(newGold, 100000), newPlayerGems: whole(newGems, 10000), monthlyLimit: whole(limit, 100),
    };
    errors.clear();
    if (Object.values(values).some(value => value === null) || !reason.value.trim()) {
      errors.fail(new Error('Nhập số nguyên trong giới hạn (Vàng ≤ 100.000, Gem ≤ 10.000, lượt ≤ 100) và lý do thay đổi.'), true);
      return;
    }
    const task = channel()();
    submit.disabled = true;
    errors.status.textContent = 'Đang lưu…';
    try {
      const saved = await api(path, task, { enabled: enabled.checked, ...values, version, reason: reason.value.trim() }, 'PUT');
      if (!task.current()) return;
      errors.clear();
      show(saved);
      notices.status.textContent = 'Đã lưu cấu hình mời bạn bè.';
    } catch (error) {
      if (!task.current()) return;
      if (error.status === 409) {
        errors.fail(new Error('Cấu hình vừa được người khác thay đổi. Đã tải lại bản mới nhất.'), true);
        await load();
      } else {
        errors.fail(error, true);
      }
    } finally {
      submit.disabled = false;
    }
  });

  load();
}
