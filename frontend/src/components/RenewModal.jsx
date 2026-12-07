import { useState } from "react";
import api from "../api/client";

const PLAN_OPTIONS = [
  { name: "Monthly", months: 1, price: 1500 },
  { name: "Quarterly", months: 3, price: 4000 },
  { name: "Half-Yearly", months: 6, price: 7500 },
  { name: "Annual", months: 12, price: 13000 },
];

function computeNextExpiry(currentExpiry, months) {
  const today = new Date();
  const existing = currentExpiry ? new Date(currentExpiry) : today;
  const base = existing > today ? existing : today;
  base.setMonth(base.getMonth() + months);
  return base.toISOString().split("T")[0];
}

export default function RenewModal({ member, onClose, onRenewed }) {
  const [form, setForm] = useState({
    planName: "Quarterly",
    amountPaid: 4000,
    newExpiryDate: computeNextExpiry(member.expiryDate, 3),
    paymentMode: "UPI",
  });
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  const handlePlanChange = (planName) => {
    const plan = PLAN_OPTIONS.find((p) => p.name === planName);
    if (!plan) return;
    setForm((prev) => ({
      ...prev,
      planName: plan.name,
      amountPaid: plan.price,
      newExpiryDate: computeNextExpiry(member.expiryDate, plan.months),
    }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError("");
    try {
      await api.post(`/members/${member.id}/renew`, {
        ...form,
        amountPaid: Number(form.amountPaid),
      });
      onRenewed();
    } catch (err) {
      setError(err.response?.data?.message || "Renewal failed.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/30 px-4">
      <div className="w-full max-w-md bg-white border border-[#E4E2DC] rounded-md">
        <div className="px-6 py-4 border-b border-[#E4E2DC] flex items-center justify-between">
          <div>
            <div className="font-mono text-xs text-[#71717A]">
              RENEWAL | #{member.id}
            </div>
            <h2 className="text-base font-semibold text-[#18181B]">
              {member.fullName}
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

        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          <div className="text-xs text-[#52525B] bg-[#F5F4F0] border border-[#E4E2DC] rounded px-3 py-2 flex justify-between">
            <span>Current Expiry</span>
            <span className="font-mono font-medium text-[#18181B]">
              {member.expiryDate}
            </span>
          </div>

          {error && (
            <div className="px-3 py-2 text-sm text-[#991B1B] bg-[#FEF2F2] border border-[#FECACA] rounded">
              {error}
            </div>
          )}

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
                Amount (₹)
              </label>
              <input
                type="number"
                required
                min="1"
                value={form.amountPaid}
                onChange={(e) => setForm({ ...form, amountPaid: e.target.value })}
                className="w-full px-3 py-2 text-sm font-mono border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Payment Mode
              </label>
              <select
                value={form.paymentMode}
                onChange={(e) => setForm({ ...form, paymentMode: e.target.value })}
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              >
                <option value="UPI">UPI</option>
                <option value="CASH">Cash</option>
                <option value="CARD">Card</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                New Expiry
              </label>
              <input
                type="date"
                required
                value={form.newExpiryDate}
                onChange={(e) => setForm({ ...form, newExpiryDate: e.target.value })}
                className="w-full px-3 py-2 text-sm font-mono border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
            </div>
          </div>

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
              {saving ? "Recording..." : "Confirm Renewal"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}