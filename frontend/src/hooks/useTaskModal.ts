import { createContext, useContext } from "react";
import type { TaskModalContextType } from "../context/TaskModalContext";

export const TaskModalContext = createContext<TaskModalContextType | undefined>(
  undefined
);

export const useTaskModal = (): TaskModalContextType => {
  const context = useContext(TaskModalContext);
  if (!context) {
    throw new Error("useTaskModal must be used within a TaskModalProvider");
  }
  return context;
};
