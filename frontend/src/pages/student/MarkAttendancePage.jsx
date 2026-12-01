import { useEffect, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Html5Qrcode } from "html5-qrcode";
import { Camera, CheckCircle2, MapPin } from "lucide-react";
import { studentApi } from "../../api/endpoints";
import { useToast } from "../../components/ToastProvider";
import { getOrCreateDeviceId } from "../../utils/device";
import { extractApiError, formatTime } from "../../utils/format";

export function MarkAttendancePage() {
  const [searchParams] = useSearchParams();
  const toast = useToast();
  const queryClient = useQueryClient();

  const todayQuery = useQuery({ queryKey: ["student", "today"], queryFn: studentApi.today });
  const openSessions = (todayQuery.data || []).filter((s) => s.status === "OPEN");

  const [sessionId, setSessionId] = useState(searchParams.get("sessionId") || "");
  const [token, setToken] = useState("");
  const [scanning, setScanning] = useState(false);
  const [coords, setCoords] = useState(null);
  const [geoStatus, setGeoStatus] = useState("");
  const [lastResult, setLastResult] = useState(null);
  const scannerRef = useRef(null);

  useEffect(() => {
    if (!sessionId && openSessions.length > 0) {
      setSessionId(String(openSessions[0].id));
    }
  }, [openSessions, sessionId]);

  useEffect(() => {
    return () => {
      if (scannerRef.current) {
        scannerRef.current.stop().catch(() => {});
        scannerRef.current = null;
      }
    };
  }, []);

  const markMutation = useMutation({
    mutationFn: (payload) => studentApi.markAttendance(payload),
    onSuccess: (res) => {
      setLastResult(res);
      setToken("");
      toast.success(`Attendance marked: ${res.status}`);
      queryClient.invalidateQueries({ queryKey: ["student"] });
    },
    onError: (err) => {
      toast.error(extractApiError(err, "Could not mark attendance"));
    }
  });

  const captureLocation = () => {
    if (!navigator.geolocation) {
      setGeoStatus("Geolocation unavailable in this browser");
      return;
    }
    setGeoStatus("Fetching GPS...");
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setCoords({
          latitude: Number(pos.coords.latitude.toFixed(6)),
          longitude: Number(pos.coords.longitude.toFixed(6))
        });
        setGeoStatus(`Locked (${pos.coords.latitude.toFixed(4)}, ${pos.coords.longitude.toFixed(4)})`);
      },
      (err) => setGeoStatus(`Location unavailable: ${err.message}`),
      { enableHighAccuracy: true, timeout: 8000 }
    );
  };

  const submitMark = (submittedToken, overrideSessionId) => {
    const sid = Number(overrideSessionId || sessionId);
    if (!sid) {
      toast.error("Select an open session first");
      return;
    }
    markMutation.mutate({
      sessionId: sid,
      token: submittedToken.trim(),
      deviceId: getOrCreateDeviceId(),
      ...(coords ? coords : {})
    });
  };

  const toggleScanner = async () => {
    if (scanning) {
      if (scannerRef.current) {
        await scannerRef.current.stop().catch(() => {});
        scannerRef.current = null;
      }
      setScanning(false);
      return;
    }

    try {
      setScanning(true);
      const scanner = new Html5Qrcode("qr-reader");
      scannerRef.current = scanner;
      await scanner.start(
        { facingMode: "environment" },
        { fps: 10, qrbox: { width: 240, height: 240 } },
        async (decodedText) => {
          let parsedToken = decodedText;
          let parsedSessionId = sessionId;
          try {
            const obj = JSON.parse(decodedText);
            if (obj.token) parsedToken = obj.token;
            if (obj.sessionId) parsedSessionId = String(obj.sessionId);
          } catch {
            // Raw token string
          }
          setToken(parsedToken);
          if (parsedSessionId) setSessionId(parsedSessionId);
          await scanner.stop().catch(() => {});
          scannerRef.current = null;
          setScanning(false);
          submitMark(parsedToken, parsedSessionId);
        },
        () => {}
      );
    } catch (err) {
      setScanning(false);
      toast.error(err?.message || "Camera access failed; use the 6-digit code fallback below");
    }
  };

  return (
    <div className="max-w-xl mx-auto space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Mark Attendance</h1>
        <p className="text-sm text-slate-500">
          Scan the projector QR code or type the 6-digit rotating code shown by your faculty.
        </p>
      </div>

      {lastResult && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-4 flex items-center gap-3 text-emerald-900">
          <CheckCircle2 className="h-6 w-6 text-emerald-600 shrink-0" />
          <div className="text-sm">
            <p className="font-semibold">Recorded: {lastResult.status}</p>
            <p className="text-xs text-emerald-700">
              Method: {lastResult.method} · Verification: {lastResult.verificationResult}
            </p>
          </div>
        </div>
      )}

      <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm space-y-5">
        <div>
          <label htmlFor="mark-session" className="block text-sm font-medium text-slate-700">
            Open Session
          </label>
          <select
            id="mark-session"
            value={sessionId}
            onChange={(e) => setSessionId(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
          >
            <option value="">Select open session</option>
            {openSessions.map((s) => (
              <option key={s.id} value={s.id}>
                {s.subjectCode} — {s.subjectName} ({formatTime(s.startTime)}-{formatTime(s.endTime)}, {s.roomName})
              </option>
            ))}
          </select>
          {openSessions.length === 0 && (
            <p className="mt-1 text-xs text-amber-700">No OPEN sessions right now. Wait for faculty to open class.</p>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <button
            type="button"
            onClick={toggleScanner}
            className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800"
          >
            <Camera className="h-4 w-4" />
            {scanning ? "Stop Camera Scanner" : "Scan QR with Camera"}
          </button>

          <button
            type="button"
            onClick={captureLocation}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <MapPin className="h-4 w-4" />
            Attach GPS Location
          </button>
          {geoStatus && <span className="text-xs text-slate-500">{geoStatus}</span>}
        </div>

        <div id="qr-reader" className={scanning ? "rounded-lg overflow-hidden border border-slate-300" : "hidden"} />

        <form
          onSubmit={(e) => {
            e.preventDefault();
            submitMark(token);
          }}
          className="space-y-3 border-t border-slate-200 pt-4"
        >
          <div>
            <label htmlFor="manual-code" className="block text-sm font-medium text-slate-700">
              6-Digit Code or QR Token
            </label>
            <input
              id="manual-code"
              required
              value={token}
              onChange={(e) => setToken(e.target.value)}
              placeholder="Enter 6-digit code (e.g. 482910) or scanned token"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-mono"
            />
          </div>
          <button
            type="submit"
            disabled={markMutation.isPending || !token.trim()}
            className="w-full rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {markMutation.isPending ? "Submitting..." : "Submit Attendance"}
          </button>
        </form>
      </div>
    </div>
  );
}
