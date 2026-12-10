import { useState } from "react";
import api from "../api/client";
import { PAYMENT_MODES, PLAN_OPTIONS } from "../constants";
import { addMonthsFromTodayISO, todayISO } from "../utils/dates";

export default function MemberDrawer({ member, onClose, onSaved }) {
  const isEdit = Boolean(member);

  const [form, setForm] = useState({
    fullName: member?.fullName || "",
    phone: member?.phone || "",
    email: member?.email || "",
    planName: member?.planName || "Quarterly",
    amountPaid: member?.amountPaid ?? 4000,
    startDate: member?.startDate || todayISO(),
    expiryDate: member?.expiryDate || addMonthsFromTodayISO(3),
    paymentMode: "UPI",
  });
  const [fieldErrors, setFieldErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [saving, setSaving] = useState(false);

  const handlePlanChange = (planName) => {
    const plan = PLAN_OPTIONS.find((p) => p.name === planName);
    setForm((prev) => ({
      ...prev,
      planName,
      amountPaid: plan ? plan.price : prev.amountPaid,
      expiryDate: plan && !isEdit ? addMonthsFromTodayISO(plan.months) : prev.expiryDate,
    }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSaving(true);
    setFieldErrors({});
    setServerError("");

    const payload = {
      ...form,
      amountPaid: Number(form.amountPaid),
      email: form.email.trim() || null,
    };

    try {
      if (isEdit) {
        await api.put(`/members/${member.id}`, payload);
      } else {
        await api.post("/members", payload);
      }
      onSaved();
    } catch (err) {
      const data = err.response?.data;
      if (data?.fieldErrors) {
        setFieldErrors(data.fieldErrors);
      }
      setServerError(data?.message || "Failed to save member record.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-black/30">
      <div className="w-full max-w-md bg-white h-full border-l border-[#E4E2DC] flex flex-col">
        <div className="px-6 py-4 border-b border-[#E4E2DC] flex items-center justify-between">
          <div>
            <div className="font-mono text-xs text-[#71717A]">
              {isEdit ? `MEMBER #${member.id}` : "NEW REGISTRATION"}
            </div>
            <h2 className="text-lg font-semibold text-[#18181B]">
              {isEdit ? "Edit Member" : "Add Member"}
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="text-sm text-[#52525B] hover:text-[#18181B] px-2 py-1 border border-[#E4E2DC] rounded cursor-pointer"
          >
            Close
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4 overflow-y-auto flex-1">
          {serverError && (
            <div className="px-3 py-2 text-sm text-[#991B1B] bg-[#FEF2F2] border border-[#FECACA] rounded">
              {serverError}
            </div>
          )}

          <div>
            <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
              Full Name
            </label>
            <input
              type="text"
              required
              value={form.fullName}
              onChange={(e) => setForm({ ...form, fullName: e.target.value })}
              className="w-full px-3 py-2 text-sm border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
            />
            {fieldErrors.fullName && (
              <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.fullName}</p>
            )}
          </div>

          <div>
            <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
              Phone (10 digits)
            </label>
            <input
              type="tel"
              required
              maxLength={10}
              value={form.phone}
              onChange={(e) => setForm({ ...form, phone: e.target.value.replace(/\D/g, "") })}
              className="w-full px-3 py-2 text-sm font-mono border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
            />
            {fieldErrors.phone && (
              <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.phone}</p>
            )}
          </div>

          <div>
            <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
              Email (Optional)
            </label>
            <input
              type="email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
              className="w-full px-3 py-2 text-sm border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
            />
            {fieldErrors.email && (
              <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.email}</p>
            )}
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Plan
              </label>
              <select
                value={form.planName}
                onChange={(e) => handlePlanChange(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              >
                {PLAN_OPTIONS.map((p) => (
                  <option key={p.name} value={p.name}>
                    {p.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Amount Paid (₹)
              </label>
              <input
                type="number"
                required
                min="1"
                value={form.amountPaid}
                onChange={(e) => setForm({ ...form, amountPaid: e.target.value })}
                className="w-full px-3 py-2 text-sm font-mono border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
              {fieldErrors.amountPaid && (
                <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.amountPaid}</p>
              )}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Start Date
              </label>
              <input
                type="date"
                value={form.startDate}
                onChange={(e) => setForm({ ...form, startDate: e.target.value })}
                className="w-full px-3 py-2 text-sm font-mono border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
            </div>

            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Expiry Date
              </label>
              <input
                type="date"
                required
                value={form.expiryDate}
                onChange={(e) => setForm({ ...form, expiryDate: e.target.value })}
                className="w-full px-3 py-2 text-sm font-mono border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
            </div>
          </div>

          {!isEdit && (
            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Payment Mode
              </label>
              <select
                value={form.paymentMode}
                onChange={(e) => setForm({ ...form, paymentMode: e.target.value })}
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              >
                {PAYMENT_MODES.map((m) => (
                  <option key={m.value} value={m.value}>
                    {m.label}
                  </option>
                ))}
              </select>
              {fieldErrors.paymentMode && (
                <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.paymentMode}</p>
              )}
            </div>
          )}

          <div className="pt-4 border-t border-[#E4E2DC] flex justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 text-sm text-[#52525B] bg-white border border-[#D4D2CC] rounded hover:bg-[#F5F4F0] cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saving}
              className="px-4 py-2 text-sm font-medium text-white bg-[#C2410C] hover:bg-[#9A3412] disabled:opacity-50 rounded cursor-pointer"
            >
              {saving ? "Saving..." : isEdit ? "Save Changes" : "Register Member"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
