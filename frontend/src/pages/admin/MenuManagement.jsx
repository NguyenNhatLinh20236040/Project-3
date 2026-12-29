import React, { useState, useEffect } from 'react';
import { menuApi } from '../../api/menuApi';
import { kitchenApi } from '../../api/kitchenApi';
import CategoryModal from '../../components/CategoryModal';
import { useToast } from '../../context/ToastContext';
import { 
  Plus, 
  Search, 
  Edit2, 
  Trash2, 
  Check, 
  X, 
  BookOpen, 
  Flame, 
  Leaf, 
  AlertCircle 
} from 'lucide-react';

export default function MenuManagement() {
  const [categories, setCategories] = useState([]);
  const [menuItems, setMenuItems] = useState([]);
  const [selectedCategory, setSelectedCategory] = useState(null);
  const [keyword, setKeyword] = useState('');
  const [loading, setLoading] = useState(true);
  const { showToast } = useToast();

  // Modal State
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [isCategoryOpen, setIsCategoryOpen] = useState(false);
  const [editingItem, setEditingItem] = useState(null);
  const [deletingItem, setDeletingItem] = useState(null);
  const [formData, setFormData] = useState({
    name: '',
    description: '',
    price: '',
    imageUrl: '',
    categoryId: '',
    isAvailable: true,
    isSpicy: false,
    isVegetarian: false,
    preparationTimeMinutes: 15,
  });
  const [formError, setFormError] = useState('');

  useEffect(() => {
    loadCategories();
    loadMenuItems();
  }, []);

  const loadCategories = async () => {
    try {
      const data = await menuApi.getCategories();
      setCategories(data || []);
      // The category being filtered on may just have been deleted
      setSelectedCategory((id) => (data?.some((c) => c.id === id) ? id : null));
      if (data && data.length > 0 && !formData.categoryId) {
        setFormData((prev) => ({ ...prev, categoryId: data[0].id }));
      }
    } catch (err) {
      console.error(err);
    }
  };

  const loadMenuItems = async () => {
    setLoading(true);
    try {
      const data = await menuApi.getMenuItems();
      setMenuItems(data || []);
    } catch (err) {
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  const handleOpenAdd = () => {
    setEditingItem(null);
    setFormData({
      name: '',
      description: '',
      price: '',
      imageUrl: '',
      categoryId: categories[0]?.id || '',
      isAvailable: true,
      isSpicy: false,
      isVegetarian: false,
      preparationTimeMinutes: 15,
    });
    setFormError('');
    setIsModalOpen(true);
  };

  const handleOpenEdit = (item) => {
    setEditingItem(item);
    setFormData({
      name: item.name,
      description: item.description || '',
      price: item.price,
      imageUrl: item.imageUrl || '',
      categoryId: item.categoryId,
      isAvailable: item.isAvailable,
      isSpicy: item.isSpicy,
      isVegetarian: item.isVegetarian,
      preparationTimeMinutes: item.preparationTimeMinutes || 15,
    });
    setFormError('');
    setIsModalOpen(true);
  };

  const handleDelete = async (item) => {
    try {
      await menuApi.deleteMenuItem(item.id);
      loadMenuItems();
      setDeletingItem(null);
      showToast(`Đã xóa món "${item.name}" khỏi thực đơn!`, 'success');
    } catch (err) {
      showToast('Xóa món thất bại: ' + err.message, 'error');
    }
  };

  const handleToggleAvailability = async (dish) => {
    try {
      // Send the wanted state: the kitchen may have changed it since this page loaded
      const saved = await kitchenApi.setAvailability(dish.id, !dish.isAvailable);
      setMenuItems((prev) => prev.map((item) => (item.id === saved.id ? saved : item)));
      showToast('Đã cập nhật trạng thái phục vụ của món!', 'success');
    } catch (err) {
      showToast('Cập nhật trạng thái thất bại: ' + err.message, 'error');
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFormError('');

    try {
      const payload = {
        name: formData.name,
        description: formData.description,
        price: Number(formData.price),
        imageUrl: formData.imageUrl,
        categoryId: Number(formData.categoryId),
        // Unchanged is not sent, so saving an old form does not put a sold-out dish back on sale
        isAvailable: editingItem?.isAvailable === formData.isAvailable ? null : formData.isAvailable,
        isSpicy: formData.isSpicy,
        isVegetarian: formData.isVegetarian,
        preparationTimeMinutes: Number(formData.preparationTimeMinutes),
      };

      if (editingItem) {
        await menuApi.updateMenuItem(editingItem.id, payload);
        showToast(`Đã cập nhật món "${formData.name}"!`, 'success');
      } else {
        await menuApi.createMenuItem(payload);
        showToast(`Đã thêm món "${formData.name}" mới!`, 'success');
      }

      setIsModalOpen(false);
      loadMenuItems();
    } catch (err) {
      setFormError(err.message || 'Lỗi khi lưu món ăn');
      showToast(err.message || 'Lỗi khi lưu món ăn', 'error');
    }
  };

  const filteredItems = menuItems.filter((item) => {
    const matchCat = !selectedCategory || item.categoryId === selectedCategory;
    const matchKey = !keyword || item.name.toLowerCase().includes(keyword.toLowerCase());
    return matchCat && matchKey;
  });

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6 text-left">
      {/* Title & Actions */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-slate-200 pb-5">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
            <BookOpen className="w-6 h-6 text-purple-600" />
            Quản Lý Thực Đơn Món Ăn
          </h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Thêm mới, chỉnh sửa thông tin, giá bán và trạng thái còn món trong nhà hàng
          </p>
        </div>

        <div className="flex flex-wrap gap-2 self-start">
          <button
            type="button"
            onClick={() => {
              loadCategories(); // dishes may have moved between categories since the page loaded
              setIsCategoryOpen(true);
            }}
            className="min-h-11 px-4 border border-slate-300 bg-white hover:bg-slate-50 text-slate-800 rounded-xl text-xs font-bold transition-colors"
          >
            Danh mục
          </button>
          <button
            onClick={handleOpenAdd}
            className="min-h-11 px-4 bg-purple-600 hover:bg-purple-700 text-white rounded-xl text-xs font-bold shadow-md shadow-purple-600/20 flex items-center gap-1.5 transition-colors"
          >
            <Plus className="w-4 h-4" /> Thêm Món Ăn Mới
          </button>
        </div>
      </div>

      {/* Filter and Search Bar */}
      <div className="flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            placeholder="Tìm theo tên món ăn..."
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            className="w-full pl-9 pr-3 py-2 text-xs bg-white border border-slate-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:outline-hidden"
          />
        </div>

        <div className="flex gap-1.5 overflow-x-auto pb-1">
          <button
            onClick={() => setSelectedCategory(null)}
            className={`px-3 py-1.5 rounded-xl text-xs font-bold whitespace-nowrap transition-colors ${
              selectedCategory === null
                ? 'bg-purple-600 text-white'
                : 'bg-white text-slate-600 border border-slate-200'
            }`}
          >
            Tất cả danh mục
          </button>
          {categories.map((c) => (
            <button
              key={c.id}
              onClick={() => setSelectedCategory(c.id)}
              className={`px-3 py-1.5 rounded-xl text-xs font-bold whitespace-nowrap transition-colors ${
                selectedCategory === c.id
                  ? 'bg-purple-600 text-white'
                  : 'bg-white text-slate-600 border border-slate-200'
              }`}
            >
              {c.name}
            </button>
          ))}
        </div>
      </div>

      {/* Menu Table */}
      <div className="bg-white rounded-3xl border border-slate-200 shadow-xs overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-slate-600 font-bold border-b border-slate-200">
              <tr>
                <th className="p-4">Hình ảnh</th>
                <th className="p-4">Tên món ăn</th>
                <th className="p-4">Danh mục</th>
                <th className="p-4">Đơn giá</th>
                <th className="p-4">Đặc điểm</th>
                <th className="p-4 text-center">Trạng thái</th>
                <th className="p-4 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan="7" className="p-8 text-center text-slate-400">Đang tải danh sách món ăn...</td>
                </tr>
              ) : filteredItems.length === 0 ? (
                <tr>
                  <td colSpan="7" className="p-8 text-center text-slate-400">Không có món ăn nào</td>
                </tr>
              ) : (
                filteredItems.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50/70 transition-colors">
                    <td className="p-4">
                      <img
                        src={item.imageUrl || 'https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=100'}
                        alt={item.name}
                        className="w-12 h-12 rounded-xl object-cover border border-slate-100"
                      />
                    </td>
                    <td className="p-4">
                      <p className="font-bold text-slate-900">{item.name}</p>
                      <p className="text-[11px] text-slate-400 line-clamp-1 mt-0.5">{item.description}</p>
                    </td>
                    <td className="p-4">
                      <span className="px-2 py-1 rounded-md bg-slate-100 text-slate-700 font-medium">
                        {item.categoryName}
                      </span>
                    </td>
                    <td className="p-4 font-bold text-amber-600">
                      {Number(item.price).toLocaleString('vi-VN')} đ
                    </td>
                    <td className="p-4">
                      <div className="flex gap-1">
                        {item.isVegetarian && (
                          <span className="p-1 rounded-md bg-emerald-100 text-emerald-700" title="Món chay">
                            <Leaf className="w-3.5 h-3.5" />
                          </span>
                        )}
                        {item.isSpicy && (
                          <span className="p-1 rounded-md bg-rose-100 text-rose-700" title="Món cay">
                            <Flame className="w-3.5 h-3.5" />
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="p-4 text-center">
                      <button
                        onClick={() => handleToggleAvailability(item)}
                        className={`px-2.5 py-1 rounded-full text-[10px] font-bold transition-all ${
                          item.isAvailable
                            ? 'bg-emerald-100 text-emerald-800 hover:bg-emerald-200'
                            : 'bg-slate-200 text-slate-600 hover:bg-slate-300'
                        }`}
                      >
                        {item.isAvailable ? 'Còn phục vụ' : 'Tạm ngưng'}
                      </button>
                    </td>
                    <td className="p-4 text-right">
                      <div className="flex items-center justify-end gap-1">
                        <button
                          onClick={() => handleOpenEdit(item)}
                          className="p-1.5 text-slate-500 hover:text-purple-600 hover:bg-purple-50 rounded-lg transition-colors"
                          title="Chỉnh sửa"
                        >
                          <Edit2 className="w-4 h-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setDeletingItem(item)}
                          className="min-w-8 min-h-8 p-1.5 text-slate-500 hover:text-rose-600 hover:bg-rose-50 rounded-lg transition-colors inline-flex items-center justify-center cursor-pointer"
                          title="Xóa món"
                          aria-label={`Xóa món ${item.name}`}
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Add / Edit Modal */}
      {isModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in">
          <div className="bg-white rounded-3xl shadow-2xl w-full max-w-lg overflow-hidden border border-slate-100">
            <div className="px-6 py-4 bg-purple-600 text-white flex items-center justify-between">
              <h3 className="font-bold text-sm">
                {editingItem ? 'Chỉnh Sửa Món Ăn' : 'Thêm Món Ăn Mới'}
              </h3>
              <button onClick={() => setIsModalOpen(false)}>
                <X className="w-5 h-5 text-purple-200 hover:text-white" />
              </button>
            </div>

            <form onSubmit={handleSubmit} className="p-6 space-y-4 text-xs">
              {formError && (
                <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700">
                  {formError}
                </div>
              )}

              <div className="grid grid-cols-2 gap-3">
                <div className="col-span-2">
                  <label className="block font-semibold text-slate-700 mb-1">Tên món ăn *</label>
                  <input
                    type="text"
                    required
                    value={formData.name}
                    onChange={(e) => setFormData({ ...formData, name: e.target.value })}
                    className="w-full px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:outline-hidden"
                  />
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Danh mục *</label>
                  <select
                    value={formData.categoryId}
                    onChange={(e) => setFormData({ ...formData, categoryId: e.target.value })}
                    className="w-full px-3 py-2 border border-slate-300 rounded-xl bg-white focus:ring-2 focus:ring-purple-500 focus:outline-hidden"
                  >
                    {categories.map((c) => (
                      <option key={c.id} value={c.id}>{c.name}</option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block font-semibold text-slate-700 mb-1">Đơn giá (VND) *</label>
                  <input
                    type="number"
                    required
                    min="1000"
                    step="1000"
                    value={formData.price}
                    onChange={(e) => setFormData({ ...formData, price: e.target.value })}
                    className="w-full px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:outline-hidden"
                  />
                  {formData.price && !isNaN(Number(formData.price)) && Number(formData.price) > 0 && (
                    <span className="text-[11px] font-bold text-amber-600 mt-1 block">
                      ≈ {Number(formData.price).toLocaleString('vi-VN')} đ
                    </span>
                  )}
                </div>

                <div className="col-span-2">
                  <label className="block font-semibold text-slate-700 mb-1">Link hình ảnh (URL)</label>
                  <div className="flex gap-3 items-center">
                    <input
                      type="text"
                      value={formData.imageUrl}
                      onChange={(e) => setFormData({ ...formData, imageUrl: e.target.value })}
                      placeholder="/images/menu/ten-mon.jpg hoặc https://..."
                      className="flex-1 px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:outline-hidden"
                    />
                    <div className="w-12 h-12 rounded-xl bg-slate-100 border border-slate-200 overflow-hidden shrink-0 flex items-center justify-center">
                      {formData.imageUrl ? (
                        <img
                          src={formData.imageUrl}
                          alt="Xem trước"
                          className="w-full h-full object-cover"
                          onError={(e) => {
                            e.currentTarget.onerror = null;
                            e.currentTarget.src = '/images/menu/goi-cuon-tom-thit.jpg';
                          }}
                        />
                      ) : (
                        <span className="text-[10px] text-slate-400">Xem trước</span>
                      )}
                    </div>
                  </div>
                </div>

                <div className="col-span-2">
                  <label className="block font-semibold text-slate-700 mb-1">Mô tả món ăn</label>
                  <textarea
                    rows="2"
                    value={formData.description}
                    onChange={(e) => setFormData({ ...formData, description: e.target.value })}
                    className="w-full px-3 py-2 border border-slate-300 rounded-xl focus:ring-2 focus:ring-purple-500 focus:outline-hidden"
                  />
                </div>

                <div className="col-span-2 flex items-center gap-6 pt-1">
                  <label className="flex items-center gap-2 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={formData.isVegetarian}
                      onChange={(e) => setFormData({ ...formData, isVegetarian: e.target.checked })}
                      className="rounded text-purple-600 focus:ring-purple-500"
                    />
                    <span>🥗 Món chay</span>
                  </label>

                  <label className="flex items-center gap-2 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={formData.isSpicy}
                      onChange={(e) => setFormData({ ...formData, isSpicy: e.target.checked })}
                      className="rounded text-purple-600 focus:ring-purple-500"
                    />
                    <span>🌶️ Món cay</span>
                  </label>

                  <label className="flex items-center gap-2 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={formData.isAvailable}
                      onChange={(e) => setFormData({ ...formData, isAvailable: e.target.checked })}
                      className="rounded text-purple-600 focus:ring-purple-500"
                    />
                    <span>✅ Còn hàng</span>
                  </label>
                </div>
              </div>

              <div className="pt-3 border-t border-slate-100 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsModalOpen(false)}
                  className="px-4 py-2 border border-slate-300 text-slate-700 rounded-xl font-semibold hover:bg-slate-50"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-purple-600 hover:bg-purple-700 text-white rounded-xl font-bold shadow-md shadow-purple-600/20"
                >
                  {editingItem ? 'Lưu Thay Đổi' : 'Thêm Món'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {isCategoryOpen && (
        <CategoryModal
          categories={categories}
          onClose={() => setIsCategoryOpen(false)}
          onChanged={() => {
            loadCategories();
            loadMenuItems();
          }}
        />
      )}

      {/* Delete Confirmation Modal */}
      {deletingItem && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-950/60 backdrop-blur-xs animate-in fade-in"
        >
          <div className="bg-white rounded-2xl shadow-2xl w-full max-w-sm overflow-hidden border border-slate-200 p-5 space-y-4 text-left">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-rose-100 text-rose-600 flex items-center justify-center shrink-0">
                <Trash2 className="w-5 h-5" aria-hidden="true" />
              </div>
              <div>
                <h3 className="font-bold text-sm text-slate-900">Xác nhận xóa món ăn?</h3>
                <p className="text-xs text-slate-500 mt-0.5">
                  Bạn có chắc muốn xóa món <strong>{deletingItem.name}</strong> ({Number(deletingItem.price).toLocaleString('vi-VN')} đ) khỏi thực đơn?
                </p>
              </div>
            </div>

            <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
              <button
                type="button"
                onClick={() => setDeletingItem(null)}
                className="px-3.5 py-1.5 rounded-xl border border-slate-300 text-slate-700 text-xs font-semibold hover:bg-slate-50 transition-colors cursor-pointer"
              >
                Hủy bỏ
              </button>
              <button
                type="button"
                onClick={() => handleDelete(deletingItem)}
                className="px-4 py-1.5 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold shadow-xs transition-colors cursor-pointer"
              >
                Xác nhận xóa
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
