import { useEffect, useState } from "react";
import api from "../api/client";

const formatINR = (amount) =>
  `₹${Number(amount || 0).toLocaleString("en-IN")}`;

export default function PaymentsDrawer({ member, onClose }) {
  const [payments, setPayments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    api
      .get(`/members/${member.id}/payments`)
      .then((res) => {
        if (!cancelled) setPayments(res.data);
      })
      .catch(() => {
        if (!cancelled) setError("Could not load payment history.");
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [member.id]);

  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-black/30">
      <div className="w-full max-w-lg bg-white h-full border-l border-[#E4E2DC] flex flex-col">
        <div className="px-6 py-4 border-b border-[#E4E2DC] flex items-center justify-between">
          <div>
            <div className="font-mono text-xs text-[#71717A]">
              PAYMENT LEDGER | #{member.id}
            </div>
            <h2 className="text-lg font-semibold text-[#18181B]">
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

        <div className="p-6 overflow-y-auto flex-1">
          {loading ? (
            <p className="text-sm text-[#71717A]">Loading payment history...</p>
          ) : error ? (
            <p className="text-sm text-[#991B1B]">{error}</p>
          ) : payments.length === 0 ? (
            <p className="text-sm text-[#71717A]">
              No payment records logged for this member yet.
            </p>
          ) : (
            <table className="w-full text-left border-collapse text-sm">
              <thead>
                <tr className="border-b border-[#E4E2DC] text-xs uppercase text-[#71717A]">
                  <th className="py-2 pr-3 font-medium">Date</th>
                  <th className="py-2 pr-3 font-medium">Type</th>
                  <th className="py-2 pr-3 font-medium">Plan</th>
                  <th className="py-2 pr-3 font-medium">Mode</th>
                  <th className="py-2 text-right font-medium">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#F0EFEA]">
                {payments.map((p) => (
                  <tr key={p.id}>
                    <td className="py-2.5 pr-3 font-mono text-xs">
                      {p.paymentDate}
                    </td>
                    <td className="py-2.5 pr-3 text-xs text-[#52525B]">
                      {p.type === "NEW_JOINING" ? "New Joining" : "Renewal"}
                    </td>
                    <td className="py-2.5 pr-3">{p.planName}</td>
                    <td className="py-2.5 pr-3 font-mono text-xs text-[#52525B]">
                      {p.paymentMode}
                    </td>
                    <td className="py-2.5 text-right font-mono font-medium">
                      {formatINR(p.amount)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </div>
    </div>
  );
}
