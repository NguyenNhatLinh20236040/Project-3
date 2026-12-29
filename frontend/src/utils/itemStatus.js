// Steps of a dish, shared by the POS and the kitchen screen. undo: the step the "Hoàn tác" button goes back to.
export const ITEM_STATUS = {
  QUEUED: { label: 'Chờ nấu', next: 'COOKING', action: 'Bắt đầu nấu', chip: 'bg-amber-100 text-amber-800' },
  COOKING: { label: 'Đang nấu', next: 'READY', action: 'Nấu xong', undo: 'QUEUED', chip: 'bg-blue-100 text-blue-800' },
  READY: { label: 'Chờ bưng', next: 'SERVED', action: 'Đã ra món', undo: 'COOKING', chip: 'bg-violet-100 text-violet-800' },
  SERVED: { label: 'Đã ra món', chip: 'bg-emerald-100 text-emerald-800' },
};
