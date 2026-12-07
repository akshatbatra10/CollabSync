import { forwardRef, useState, type InputHTMLAttributes } from "react";
import EyeCloseIcon from "../../icons/eye-close.svg?react";
import EyeIcon from "../../icons/eye.svg?react";
import Input from "../form/input/InputField";

type Props = InputHTMLAttributes<HTMLInputElement> & { error?: boolean };

const PasswordInput = forwardRef<HTMLInputElement, Props>((props, ref) => {
  const [visible, setVisible] = useState(false);
  return (
    <div className="relative">
      <Input ref={ref} type={visible ? "text" : "password"} {...props} />
      <button
        type="button"
        onClick={() => setVisible((v) => !v)}
        aria-label={visible ? "Hide password" : "Show password"}
        className="absolute top-1/2 right-4 z-30 -translate-y-1/2"
      >
        {visible ? (
          <EyeIcon className="size-5 fill-gray-500 dark:fill-gray-400" />
        ) : (
          <EyeCloseIcon className="size-5 fill-gray-500 dark:fill-gray-400" />
        )}
      </button>
    </div>
  );
});
PasswordInput.displayName = "PasswordInput";
export default PasswordInput;
