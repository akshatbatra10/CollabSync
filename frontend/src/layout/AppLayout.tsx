import { SidebarProvider } from "../context/SidebarContext";
import { useSidebar } from "../hooks/useSidebar";
import { Outlet } from "react-router";
import AppHeader from "./AppHeader";
import Backdrop from "./Backdrop";
import AppSidebar from "./AppSidebar";
import { useTaskModal } from "../hooks/useTaskModal";
import TaskModal from "../components/ui/tasks/TaskModal";

const LayoutContent: React.FC = () => {
  const { isExpanded, isHovered, isMobileOpen } = useSidebar();
  return (
    <div className="min-h-screen xl:flex">
      <div>
        <AppSidebar />
        <Backdrop />
      </div>
      <div
        className={`flex-1 transition-all duration-300 ease-in-out ${
          isExpanded || isHovered ? "lg:ml-[290px]" : "lg:ml-[90px]"
        } ${isMobileOpen ? "ml-0" : ""}`}
      >
        <AppHeader />
        <div className="p-4 mx-auto max-w-(--breakpoint-2xl) md:p-6">
          <Outlet />
        </div>
      </div>
    </div>
  );
};

const AppLayout: React.FC = () => {
  const { isTaskModalOpen } = useTaskModal();
  return (
    <div>
      <div className={`${isTaskModalOpen ? "blur-sm" : ""}`}>
        <SidebarProvider>
          <LayoutContent />
        </SidebarProvider>
      </div>
      {isTaskModalOpen && <TaskModal />}
    </div>
  );
};

export default AppLayout;
