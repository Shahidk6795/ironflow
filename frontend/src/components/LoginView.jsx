import { useState } from "react";
import { GoogleLogin } from "@react-oauth/google";
import api from "../api/client";

const GOOGLE_ENABLED = Boolean(import.meta.env.VITE_GOOGLE_CLIENT_ID);

export default function LoginView({ onLogin }) {
  const [mode, setMode] = useState("LOGIN"); // "LOGIN" | "REGISTER"

  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");

  const [regForm, setRegForm] = useState({
    gymName: "",
    ownerName: "",
    phone: "",
    username: "",
    password: "",
  });

  const [fieldErrors, setFieldErrors] = useState({});
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const persistAndEnter = (data) => {
    localStorage.setItem("ironflow_token", data.token);
    localStorage.setItem("ironflow_user", data.username);
    localStorage.setItem("ironflow_gym_name", data.gymName || "IronFlow HQ");
    localStorage.setItem("ironflow_role", data.role || "ADMIN");
    onLogin(data);
  };

  const handleLogin = async (e) => {
    e.preventDefault();
    setError("");
    setFieldErrors({});
    setSubmitting(true);
    try {
      const { data } = await api.post("/auth/login", { username, password });
      persistAndEnter(data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
          "Unable to sign in. Check that the backend is running."
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleRegister = async (e) => {
    e.preventDefault();
    setError("");
    setFieldErrors({});
    setSubmitting(true);
    try {
      const { data } = await api.post("/auth/register-gym", regForm);
      persistAndEnter(data);
    } catch (err) {
      const resData = err.response?.data;
      if (resData?.fieldErrors) {
        setFieldErrors(resData.fieldErrors);
      }
      setError(
        resData?.message ||
          "Unable to register gym. Check that the backend is running."
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleGoogleSuccess = async (credentialResponse) => {
    const idToken = credentialResponse?.credential;
    if (!idToken) {
      setError("Google did not return a sign-in token. Please try again.");
      return;
    }
    setError("");
    setFieldErrors({});
    setSubmitting(true);
    try {
      const { data } = await api.post("/auth/google", { idToken });
      persistAndEnter(data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
          "Google sign-in failed. Check that the backend is running."
      );
    } finally {
      setSubmitting(false);
    }
  };

  const switchMode = (nextMode) => {
    setMode(nextMode);
    setError("");
    setFieldErrors({});
  };

  return (
    <div className="min-h-screen flex items-center justify-center px-4 py-8">
      <div className="w-full max-w-sm bg-white border border-[#E4E2DC] rounded-md p-6">
        <div className="mb-5 pb-4 border-b border-[#E4E2DC]">
          <div className="font-mono text-xs uppercase tracking-wider text-[#71717A]">
            IronFlow Platform
          </div>
          <h1 className="text-xl font-semibold text-[#18181B] mt-1">
            {mode === "LOGIN" ? "Front Desk Sign In" : "Register Your Gym"}
          </h1>
        </div>

        <div className="grid grid-cols-2 gap-1 p-1 mb-5 bg-[#F5F4F0] border border-[#E4E2DC] rounded text-xs font-medium">
          <button
            type="button"
            onClick={() => switchMode("LOGIN")}
            className={`py-1.5 rounded cursor-pointer ${
              mode === "LOGIN"
                ? "bg-white text-[#18181B] shadow-xs"
                : "text-[#71717A] hover:text-[#18181B]"
            }`}
          >
            Sign In
          </button>
          <button
            type="button"
            onClick={() => switchMode("REGISTER")}
            className={`py-1.5 rounded cursor-pointer ${
              mode === "REGISTER"
                ? "bg-white text-[#18181B] shadow-xs"
                : "text-[#71717A] hover:text-[#18181B]"
            }`}
          >
            Register Gym
          </button>
        </div>

        {error && (
          <div className="mb-4 px-3 py-2 text-sm text-[#991B1B] bg-[#FEF2F2] border border-[#FECACA] rounded">
            {error}
          </div>
        )}

        {GOOGLE_ENABLED && (
          <div className="mb-5">
            <div className={`flex justify-center ${submitting ? "opacity-50 pointer-events-none" : ""}`}>
              <GoogleLogin
                onSuccess={handleGoogleSuccess}
                onError={() => setError("Google sign-in was cancelled or failed.")}
                text="continue_with"
                shape="rectangular"
                width="300"
              />
            </div>
            <div className="flex items-center gap-3 mt-5 text-xs uppercase tracking-wide text-[#71717A]">
              <span className="flex-1 h-px bg-[#E4E2DC]" />
              or
              <span className="flex-1 h-px bg-[#E4E2DC]" />
            </div>
          </div>
        )}

        {mode === "LOGIN" ? (
          <form onSubmit={handleLogin} className="space-y-4">
            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1.5">
                Username
              </label>
              <input
                type="text"
                required
                autoFocus
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
            </div>

            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1.5">
                Password
              </label>
              <input
                type="password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full py-2.5 px-4 text-sm font-medium text-white bg-[#C2410C] hover:bg-[#9A3412] disabled:opacity-50 rounded cursor-pointer"
            >
              {submitting ? "Signing in..." : "Sign in"}
            </button>
          </form>
        ) : (
          <form onSubmit={handleRegister} className="space-y-3.5">
            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Gym Name
              </label>
              <input
                type="text"
                required
                placeholder="e.g. PowerHouse Fitness"
                value={regForm.gymName}
                onChange={(e) =>
                  setRegForm({ ...regForm, gymName: e.target.value })
                }
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
              {fieldErrors.gymName && (
                <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.gymName}</p>
              )}
            </div>

            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Owner Name
              </label>
              <input
                type="text"
                required
                value={regForm.ownerName}
                onChange={(e) =>
                  setRegForm({ ...regForm, ownerName: e.target.value })
                }
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
              {fieldErrors.ownerName && (
                <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.ownerName}</p>
              )}
            </div>

            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Gym Phone (10 digits)
              </label>
              <input
                type="tel"
                required
                maxLength={10}
                value={regForm.phone}
                onChange={(e) =>
                  setRegForm({
                    ...regForm,
                    phone: e.target.value.replace(/\D/g, ""),
                  })
                }
                className="w-full px-3 py-2 text-sm font-mono bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
              {fieldErrors.phone && (
                <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.phone}</p>
              )}
            </div>

            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Admin Username
              </label>
              <input
                type="text"
                required
                value={regForm.username}
                onChange={(e) =>
                  setRegForm({ ...regForm, username: e.target.value })
                }
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
              {fieldErrors.username && (
                <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.username}</p>
              )}
            </div>

            <div>
              <label className="block text-xs font-medium uppercase tracking-wide text-[#52525B] mb-1">
                Password
              </label>
              <input
                type="password"
                required
                minLength={6}
                value={regForm.password}
                onChange={(e) =>
                  setRegForm({ ...regForm, password: e.target.value })
                }
                className="w-full px-3 py-2 text-sm bg-white border border-[#D4D2CC] rounded focus:outline-none focus:border-[#18181B]"
              />
              {fieldErrors.password && (
                <p className="text-xs text-[#991B1B] mt-1">{fieldErrors.password}</p>
              )}
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full py-2.5 px-4 text-sm font-medium text-white bg-[#C2410C] hover:bg-[#9A3412] disabled:opacity-50 rounded cursor-pointer"
            >
              {submitting ? "Creating workspace..." : "Create Gym Workspace"}
            </button>
          </form>
        )}
      </div>
    </div>
  );
}
