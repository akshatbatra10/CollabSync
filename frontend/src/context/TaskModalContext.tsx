import React, { useState, type ReactNode } from "react";
import { TaskModalContext } from "../hooks/useTaskModal";

// Define the context type
export interface TaskModalContextType {
  isTaskModalOpen: boolean;
  setTaskModalOpen: React.Dispatch<React.SetStateAction<boolean>>;
}

// Create a provider component
export const TaskModalProvider: React.FC<{ children: ReactNode }> = ({
  children,
}) => {
  const [isTaskModalOpen, setTaskModalOpen] = useState(false);

  return (
    <TaskModalContext.Provider value={{ isTaskModalOpen, setTaskModalOpen }}>
      {children}
    </TaskModalContext.Provider>
  );
};
