import type React from "react";

interface ButtonProps {
  text: string;
  isLoading: boolean;
  loadingText: string;
  onClick?: () => void;
  type: "button" | "submit" | "reset";
  color: string;
}

const Button: React.FC<ButtonProps> = ({
  text,
  onClick,
  type,
  color,
  loadingText,
  isLoading,
}) => {
  return (
    <button
      type={type}
      onClick={onClick}
      className={`w-full py-3 rounded-md ${color} text-white hover:${
        color === "bg-blue-500" ? "bg-blue-600" : "bg-green-600"
      } focus:outline-none focus:ring-2 focus:ring-blue-500`}
    >
      {isLoading ? loadingText : text}
    </button>
  );
};

export default Button;
