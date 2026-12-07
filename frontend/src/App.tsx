import { BrowserRouter, Route, Routes } from "react-router-dom";
import { Toaster } from "react-hot-toast";
import AppLayout from "./layout/AppLayout";
import { GuestRoute, ProtectedRoute } from "./components/routing/ProtectedRoute";
import { RealtimeProvider } from "./context/RealtimeProvider";
import SignIn from "./pages/AuthPages/SignIn";
import SignUp from "./pages/AuthPages/SignUp";
import ProjectsPage from "./pages/ProjectsPage";
import BoardPage from "./pages/BoardPage";
import NotFound from "./pages/OtherPage/NotFound";

export default function App() {
  return (
    <BrowserRouter>
      <Toaster position="top-right" toastOptions={{ duration: 4000, className: "text-sm" }} />
      <Routes>
        <Route element={<ProtectedRoute />}>
          <Route
            element={
              <RealtimeProvider>
                <AppLayout />
              </RealtimeProvider>
            }
          >
            <Route path="/" element={<ProjectsPage />} />
            <Route path="/projects/:projectId" element={<BoardPage />} />
          </Route>
        </Route>
        <Route element={<GuestRoute />}>
          <Route path="/signin" element={<SignIn />} />
          <Route path="/signup" element={<SignUp />} />
        </Route>
        <Route path="*" element={<NotFound />} />
      </Routes>
    </BrowserRouter>
  );
}
