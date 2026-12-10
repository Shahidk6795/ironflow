import { useCallback, useEffect, useMemo, useState } from "react";
import api from "./api/client";
import LoginView from "./components/LoginView";
import MemberDrawer from "./components/MemberDrawer";
import RenewModal from "./components/RenewModal";
import PaymentsDrawer from "./components/PaymentsDrawer";

const formatINR = (amount) =>
  `₹${Number(amount || 0).toLocaleString("en-IN")}`;

function getMemberStatus(expiryDate) {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const exp = new Date(expiryDate + "T00:00:00");
  const diffDays = Math.ceil((exp - today) / (1000 * 60 * 60 * 24));
  if (diffDays < 0) return "EXPIRED";
  if (diffDays <= 7) return "EXPIRING";
  return "ACTIVE";
}

export default function App() {
  const [token, setToken] = useState(() => localStorage.getItem("ironflow_token"));
  const [username, setUsername] = useState(
    () => localStorage.getItem("ironflow_user") || "admin"
  );
  const [gymName, setGymName] = useState(
    () => localStorage.getItem("ironflow_gym_name") || "IronFlow HQ"
  );
  const [role, setRole] = useState(
    () => localStorage.getItem("ironflow_role") || "ADMIN"
  );

  const [activeView, setActiveView] = useState("MEMBERS"); // "MEMBERS" | "GYMS"
  const [gyms, setGyms] = useState([]);
  const [gymsLoading, setGymsLoading] = useState(false);

  const [members, setMembers] = useState([]);
  const [stats, setStats] = useState({
    totalMembers: 0,
    activeMembers: 0,
    expiredMembers: 0,
    expiringIn7Days: 0,
    monthlyRevenue: 0,
    totalRevenue: 0,
  });
  const [loading, setLoading] = useState(() =>
    Boolean(localStorage.getItem("ironflow_token"))
  );
  const [error, setError] = useState("");
  const [refreshKey, setRefreshKey] = useState(0);

  const [search, setSearch] = useState("");
  const [filter, setFilter] = useState("ALL");

  const [drawerOpen, setDrawerOpen] = useState(false);
  const [editingMember, setEditingMember] = useState(null);
  const [renewingMember, setRenewingMember] = useState(null);
  const [paymentsMember, setPaymentsMember] = useState(null);

  const isSuperAdmin = role === "SUPER_ADMIN";

  useEffect(() => {
    document.title = token ? `${gymName} | IronFlow` : "IronFlow | Front Desk";
  }, [token, gymName]);

  const handleLogout = useCallback(() => {
    localStorage.removeItem("ironflow_token");
    localStorage.removeItem("ironflow_user");
    localStorage.removeItem("ironflow_gym_name");
    localStorage.removeItem("ironflow_role");
    setToken(null);
    setRole("ADMIN");
    setActiveView("MEMBERS");
    setMembers([]);
    setGyms([]);
  }, []);

  const triggerRefresh = useCallback(() => {
    setLoading(true);
    setRefreshKey((k) => k + 1);
  }, []);

  useEffect(() => {
    if (!token) return;

    let cancelled = false;

    Promise.all([api.get("/members"), api.get("/dashboard/stats")])
      .then(([membersRes, statsRes]) => {
        if (cancelled) return;
        setMembers(membersRes.data);
        setStats(statsRes.data);
        setError("");
      })
      .catch((err) => {
        if (cancelled) return;
        if (err.response?.status === 401 || err.response?.status === 403) {
          handleLogout();
        } else {
          setError("Cannot reach the IronFlow API. Check that the backend is running.");
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [token, refreshKey, handleLogout]);

  useEffect(() => {
    if (!token || !isSuperAdmin || activeView !== "GYMS") return;

    let cancelled = false;
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setGymsLoading(true);

    api
      .get("/super-admin/gyms")
      .then((res) => {
        if (!cancelled) {
          setGyms(res.data);
          setError("");
        }
      })
      .catch(() => {
        if (!cancelled) setError("Could not load platform gyms.");
      })
      .finally(() => {
        if (!cancelled) setGymsLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [token, isSuperAdmin, activeView, refreshKey]);

  const handleDelete = async (member) => {
    const confirmed = window.confirm(
      `Remove ${member.fullName} (#${member.id}) from the directory? Their payment history is kept for your revenue records.`
    );
    if (!confirmed) return;
    try {
      await api.delete(`/members/${member.id}`);
      triggerRefresh();
    } catch {
      setError("Failed to delete member.");
    }
  };

  const filteredMembers = useMemo(() => {
    const q = search.trim().toLowerCase();
    return members.filter((m) => {
      const status = getMemberStatus(m.expiryDate);
      if (filter === "ACTIVE" && status === "EXPIRED") return false;
      if (filter === "EXPIRING" && status !== "EXPIRING") return false;
      if (filter === "EXPIRED" && status !== "EXPIRED") return false;

      if (!q) return true;
      return (
        m.fullName.toLowerCase().includes(q) ||
        m.phone.includes(q) ||
        m.planName.toLowerCase().includes(q) ||
        String(m.id) === q
      );
    });
  }, [members, search, filter]);

  if (!token) {
    return (
      <LoginView
        onLogin={(data) => {
          setToken(data.token);
          setUsername(data.username);
          setGymName(data.gymName || "IronFlow HQ");
          setRole(data.role || "ADMIN");
          setActiveView("MEMBERS");
          setLoading(true);
        }}
      />
    );
  }

  return (
    <div className="min-h-screen flex flex-col md:flex-row">
      <aside className="w-full md:w-56 bg-[#18181B] text-[#F5F4F0] flex flex-col justify-between shrink-0">
        <div>
          <div className="px-5 py-5 border-b border-[#27272A]">
            <div className="text-sm font-semibold text-white truncate" title={gymName}>
              {gymName}
            </div>
            <div className="font-mono text-[11px] uppercase tracking-widest text-[#A1A1AA] mt-0.5">
              {isSuperAdmin ? "Platform Super Admin" : "Powered by IronFlow"}
            </div>
          </div>

          <nav className="p-3 space-y-1 text-sm">
            <button
              type="button"
              onClick={() => {
                setActiveView("MEMBERS");
                setFilter("ALL");
              }}
              className={`w-full text-left px-3 py-2 rounded cursor-pointer ${
                activeView === "MEMBERS" && filter !== "EXPIRING"
                  ? "bg-[#27272A] text-white font-medium"
                  : "text-[#A1A1AA] hover:text-white"
              }`}
            >
              Members Directory
            </button>
            <button
              type="button"
              onClick={() => {
                setActiveView("MEMBERS");
                setFilter("EXPIRING");
              }}
              className={`w-full text-left px-3 py-2 rounded flex items-center justify-between cursor-pointer ${
                activeView === "MEMBERS" && filter === "EXPIRING"
                  ? "bg-[#27272A] text-white font-medium"
                  : "text-[#A1A1AA] hover:text-white"
              }`}
            >
              <span>Expiring Soon</span>
              <span className="font-mono text-xs px-1.5 py-0.5 rounded bg-[#3F3F46] text-[#F5F4F0]">
                {stats.expiringIn7Days}
              </span>
            </button>

            {isSuperAdmin && (
              <button
                type="button"
                onClick={() => setActiveView("GYMS")}
                className={`w-full text-left px-3 py-2 rounded flex items-center justify-between cursor-pointer ${
                  activeView === "GYMS"
                    ? "bg-[#27272A] text-white font-medium"
                    : "text-[#A1A1AA] hover:text-white"
                }`}
              >
                <span>Platform Gyms</span>
                {gyms.length > 0 && (
                  <span className="font-mono text-xs px-1.5 py-0.5 rounded bg-[#C2410C] text-white">
                    {gyms.length}
                  </span>
                )}
              </button>
            )}
          </nav>
        </div>

        <div className="p-4 border-t border-[#27272A] flex items-center justify-between text-xs">
          <div>
            <div className="text-[#A1A1AA]">Signed in as</div>
            <div className="font-mono text-[#F5F4F0] mt-0.5">{username}</div>
          </div>
          <button
            type="button"
            onClick={handleLogout}
            className="px-2.5 py-1.5 border border-[#3F3F46] rounded text-[#D4D4D8] hover:text-white hover:border-[#71717A] cursor-pointer"
          >
            Sign out
          </button>
        </div>
      </aside>

      <main className="flex-1 min-w-0 p-5 md:p-8 max-w-6xl">
        {activeView === "GYMS" && isSuperAdmin ? (
          <>
            <header className="flex flex-wrap items-center justify-between gap-4 pb-5 border-b border-[#E4E2DC]">
              <div>
                <h1 className="text-2xl font-semibold text-[#18181B]">
                  Platform Gyms ({gyms.length})
                </h1>
                <p className="text-sm text-[#71717A] mt-0.5">
                  All registered tenant workspaces on IronFlow
                </p>
              </div>
              <button
                type="button"
                onClick={triggerRefresh}
                className="px-4 py-2 text-sm font-medium text-[#18181B] bg-white border border-[#D4D2CC] hover:bg-[#FAF9F6] rounded cursor-pointer"
              >
                Refresh
              </button>
            </header>

            {error && (
              <div className="mt-4 px-4 py-2.5 text-sm text-[#991B1B] bg-[#FEF2F2] border border-[#FECACA] rounded">
                {error}
              </div>
            )}

            <div className="mt-5 bg-white border border-[#E4E2DC] rounded-md overflow-x-auto">
              <table className="w-full text-left border-collapse text-sm">
                <thead>
                  <tr className="border-b border-[#E4E2DC] bg-[#FAF9F6] text-xs uppercase tracking-wide text-[#71717A]">
                    <th className="py-3 px-4 font-medium">ID</th>
                    <th className="py-3 px-4 font-medium">Gym Name</th>
                    <th className="py-3 px-4 font-medium">Owner</th>
                    <th className="py-3 px-4 font-medium">Phone</th>
                    <th className="py-3 px-4 font-medium text-right">Members</th>
                    <th className="py-3 px-4 font-medium text-right">Active</th>
                    <th className="py-3 px-4 font-medium text-right">Revenue</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#F0EFEA]">
                  {gymsLoading ? (
                    <tr>
                      <td colSpan="7" className="py-10 text-center text-[#71717A]">
                        Loading gyms...
                      </td>
                    </tr>
                  ) : gyms.length === 0 ? (
                    <tr>
                      <td colSpan="7" className="py-10 text-center text-[#71717A]">
                        No gyms registered yet.
                      </td>
                    </tr>
                  ) : (
                    gyms.map((g) => (
                      <tr key={g.id} className="hover:bg-[#FAF9F6]">
                        <td className="py-3 px-4 font-mono text-xs text-[#71717A]">
                          #{g.id}
                        </td>
                        <td className="py-3 px-4 font-medium text-[#18181B]">
                          {g.name}
                        </td>
                        <td className="py-3 px-4">{g.ownerName}</td>
                        <td className="py-3 px-4 font-mono text-xs">{g.phone}</td>
                        <td className="py-3 px-4 font-mono text-right">
                          {g.totalMembers}
                        </td>
                        <td className="py-3 px-4 font-mono text-right text-[#166534]">
                          {g.activeMembers}
                        </td>
                        <td className="py-3 px-4 font-mono text-right">
                          {formatINR(g.totalRevenue)}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </>
        ) : (
          <>
            <header className="flex flex-wrap items-center justify-between gap-4 pb-5 border-b border-[#E4E2DC]">
              <div>
                <h1 className="text-2xl font-semibold text-[#18181B]">
                  {gymName} — Members Ledger
                </h1>
                <p className="text-sm text-[#71717A] mt-0.5">
                  Active subscriptions, renewals, and payment records
                </p>
              </div>
              <button
                type="button"
                onClick={() => {
                  setEditingMember(null);
                  setDrawerOpen(true);
                }}
                className="px-4 py-2 text-sm font-medium text-white bg-[#C2410C] hover:bg-[#9A3412] rounded cursor-pointer"
              >
                + Add Member
              </button>
            </header>

            <section className="mt-5 bg-white border border-[#E4E2DC] rounded-md grid grid-cols-2 sm:grid-cols-5 divide-y sm:divide-y-0 sm:divide-x divide-[#E4E2DC]">
              <div className="p-4">
                <div className="text-xs uppercase tracking-wide text-[#71717A]">
                  Total
                </div>
                <div className="font-mono text-xl font-semibold mt-1">
                  {stats.totalMembers}
                </div>
              </div>
              <div className="p-4">
                <div className="text-xs uppercase tracking-wide text-[#71717A]">
                  Active
                </div>
                <div className="font-mono text-xl font-semibold text-[#166534] mt-1">
                  {stats.activeMembers}
                </div>
              </div>
              <div className="p-4">
                <div className="text-xs uppercase tracking-wide text-[#71717A]">
                  Expiring (7d)
                </div>
                <div className="font-mono text-xl font-semibold text-[#92400E] mt-1">
                  {stats.expiringIn7Days}
                </div>
              </div>
              <div className="p-4">
                <div className="text-xs uppercase tracking-wide text-[#71717A]">
                  This Month
                </div>
                <div className="font-mono text-xl font-semibold mt-1">
                  {formatINR(stats.monthlyRevenue)}
                </div>
              </div>
              <div className="p-4 col-span-2 sm:col-span-1">
                <div className="text-xs uppercase tracking-wide text-[#71717A]">
                  All-Time
                </div>
                <div className="font-mono text-xl font-semibold mt-1">
                  {formatINR(stats.totalRevenue)}
                </div>
              </div>
            </section>

            {error && (
              <div className="mt-4 px-4 py-2.5 text-sm text-[#991B1B] bg-[#FEF2F2] border border-[#FECACA] rounded">
                {error}
              </div>
            )}

            <div className="mt-6 flex flex-wrap items-center justify-between gap-4 border-b border-[#E4E2DC]">
              <div className="flex gap-5 text-sm">
                {[
                  { id: "ALL", label: `All (${members.length})` },
                  { id: "ACTIVE", label: `Active (${stats.activeMembers})` },
                  { id: "EXPIRING", label: `Expiring in 7d (${stats.expiringIn7Days})` },
                  { id: "EXPIRED", label: `Expired (${stats.expiredMembers})` },
                ].map((tab) => (
                  <button
                    key={tab.id}
                    type="button"
                    onClick={() => setFilter(tab.id)}
                    className={`pb-3 -mb-px border-b-2 cursor-pointer ${
                      filter === tab.id
                        ? "border-[#C2410C] text-[#18181B] font-medium"
                        : "border-transparent text-[#71717A] hover:text-[#18181B]"
                    }`}
                  >
                    {tab.label}
                  </button>
                ))}
              </div>

              <div className="pb-2.5 w-full sm:w-72">
                <input
                  type="text"
                  placeholder="Search name, phone, plan, or ID..."
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  className="w-full px-3 py-1.5 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
                />
              </div>
            </div>

            <div className="mt-4 bg-white border border-[#E4E2DC] rounded-md overflow-x-auto">
              <table className="w-full text-left border-collapse text-sm">
                <thead>
                  <tr className="border-b border-[#E4E2DC] bg-[#FAF9F6] text-xs uppercase tracking-wide text-[#71717A]">
                    <th className="py-3 px-4 font-medium">ID</th>
                    <th className="py-3 px-4 font-medium">Member</th>
                    <th className="py-3 px-4 font-medium">Phone</th>
                    <th className="py-3 px-4 font-medium">Plan</th>
                    <th className="py-3 px-4 font-medium text-right">Last Paid</th>
                    <th className="py-3 px-4 font-medium">Expiry</th>
                    <th className="py-3 px-4 font-medium">Status</th>
                    <th className="py-3 px-4 font-medium text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#F0EFEA]">
                  {loading ? (
                    <tr>
                      <td colSpan="8" className="py-10 text-center text-[#71717A]">
                        Loading members...
                      </td>
                    </tr>
                  ) : filteredMembers.length === 0 ? (
                    <tr>
                      <td colSpan="8" className="py-10 text-center text-[#71717A]">
                        No members match the current filter.
                      </td>
                    </tr>
                  ) : (
                    filteredMembers.map((m) => {
                      const status = getMemberStatus(m.expiryDate);
                      return (
                        <tr key={m.id} className="hover:bg-[#FAF9F6]">
                          <td className="py-3 px-4 font-mono text-xs text-[#71717A]">
                            #{m.id}
                          </td>
                          <td className="py-3 px-4">
                            <div className="font-medium text-[#18181B]">
                              {m.fullName}
                            </div>
                            {m.email && (
                              <div className="text-xs text-[#71717A]">{m.email}</div>
                            )}
                          </td>
                          <td className="py-3 px-4 font-mono text-xs">{m.phone}</td>
                          <td className="py-3 px-4">{m.planName}</td>
                          <td className="py-3 px-4 font-mono text-right">
                            {formatINR(m.amountPaid)}
                          </td>
                          <td className="py-3 px-4 font-mono text-xs">
                            {m.expiryDate}
                          </td>
                          <td className="py-3 px-4">
                            {status === "ACTIVE" && (
                              <span className="inline-block px-2 py-0.5 text-xs font-medium rounded bg-[#DCFCE7] text-[#166534]">
                                Active
                              </span>
                            )}
                            {status === "EXPIRING" && (
                              <span className="inline-block px-2 py-0.5 text-xs font-medium rounded bg-[#FEF3C7] text-[#92400E]">
                                Expiring
                              </span>
                            )}
                            {status === "EXPIRED" && (
                              <span className="inline-block px-2 py-0.5 text-xs font-medium rounded bg-[#FEE2E2] text-[#991B1B]">
                                Expired
                              </span>
                            )}
                          </td>
                          <td className="py-3 px-4 text-right whitespace-nowrap space-x-2">
                            <button
                              type="button"
                              onClick={() => setRenewingMember(m)}
                              className="text-xs font-medium text-[#C2410C] hover:underline cursor-pointer"
                            >
                              Renew
                            </button>
                            <button
                              type="button"
                              onClick={() => {
                                setEditingMember(m);
                                setDrawerOpen(true);
                              }}
                              className="text-xs text-[#52525B] hover:text-[#18181B] hover:underline cursor-pointer"
                            >
                              Edit
                            </button>
                            <button
                              type="button"
                              onClick={() => setPaymentsMember(m)}
                              className="text-xs text-[#52525B] hover:text-[#18181B] hover:underline cursor-pointer"
                            >
                              Payments
                            </button>
                            <button
                              type="button"
                              onClick={() => handleDelete(m)}
                              className="text-xs text-[#991B1B] hover:underline cursor-pointer"
                            >
                              Delete
                            </button>
                          </td>
                        </tr>
                      );
                    })
                  )}
                </tbody>
              </table>
            </div>
          </>
        )}
      </main>

      {drawerOpen && (
        <MemberDrawer
          member={editingMember}
          onClose={() => {
            setDrawerOpen(false);
            setEditingMember(null);
          }}
          onSaved={() => {
            setDrawerOpen(false);
            setEditingMember(null);
            triggerRefresh();
          }}
        />
      )}

      {renewingMember && (
        <RenewModal
          member={renewingMember}
          onClose={() => setRenewingMember(null)}
          onRenewed={() => {
            setRenewingMember(null);
            triggerRefresh();
          }}
        />
      )}

      {paymentsMember && (
        <PaymentsDrawer
          member={paymentsMember}
          onClose={() => setPaymentsMember(null)}
        />
      )}
    </div>
  );
}
