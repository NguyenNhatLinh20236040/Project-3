// Ref for a <dialog>. Defined once, so a later render cannot reopen a dialog that is closing.
export const openModal = (el) => {
  if (el && !el.open) el.showModal();
};
