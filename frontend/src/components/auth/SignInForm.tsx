import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useForm } from "react-hook-form";
import Label from "../form/Label";
import Input from "../form/input/InputField";
import Button from "../ui/button/Button";
import { FieldError } from "../common/Fields";
import PasswordInput from "./PasswordInput";
import { useAuth } from "../../context/auth";
import { errorMessage } from "../../lib/errors";

interface FormValues {
  email: string;
  password: string;
}

export default function SignInForm() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [error, setError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>();

  const onSubmit = async ({ email, password }: FormValues) => {
    setError(null);
    try {
      await login(email, password);
      const from = (location.state as { from?: string } | null)?.from;
      navigate(from ?? "/", { replace: true });
    } catch (e) {
      setError(errorMessage(e, "Sign in failed"));
    }
  };

  return (
    <div className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center">
      <h1 className="mb-2 text-title-sm font-semibold text-gray-800 dark:text-white/90">Sign in</h1>
      <p className="mb-8 text-sm text-gray-500 dark:text-gray-400">Welcome back. Pick up where your team left off.</p>
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-6" noValidate>
        {error && (
          <div role="alert" className="rounded-lg bg-error-50 px-4 py-3 text-sm text-error-600 dark:bg-error-500/15">
            {error}
          </div>
        )}
        <div>
          <Label htmlFor="email">Email</Label>
          <Input id="email" type="email" autoComplete="email" placeholder="you@company.com" error={!!errors.email}
            {...register("email", { required: "Email is required" })} />
          <FieldError message={errors.email?.message} />
        </div>
        <div>
          <Label htmlFor="password">Password</Label>
          <PasswordInput id="password" autoComplete="current-password" placeholder="Your password"
            error={!!errors.password} {...register("password", { required: "Password is required" })} />
          <FieldError message={errors.password?.message} />
        </div>
        <Button className="w-full" size="sm" type="submit" disabled={isSubmitting}>
          {isSubmitting ? "Signing in…" : "Sign in"}
        </Button>
      </form>
      <p className="mt-5 text-sm text-gray-700 dark:text-gray-400">
        New to CollabSync?{" "}
        <Link to="/signup" className="text-brand-500 hover:text-brand-600 dark:text-brand-400">
          Create an account
        </Link>
      </p>
    </div>
  );
}
