import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useForm } from "react-hook-form";
import Label from "../form/Label";
import Input from "../form/input/InputField";
import Button from "../ui/button/Button";
import { FieldError } from "../common/Fields";
import PasswordInput from "./PasswordInput";
import { useAuth } from "../../context/auth";
import { errorMessage } from "../../lib/errors";

interface FormValues {
  fullName: string;
  username: string;
  email: string;
  password: string;
}

export default function SignUpForm() {
  const { signup } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>();

  const onSubmit = async (values: FormValues) => {
    setError(null);
    try {
      await signup(values);
      navigate("/", { replace: true });
    } catch (e) {
      setError(errorMessage(e, "Sign up failed"));
    }
  };

  return (
    <div className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center">
      <h1 className="mb-2 text-title-sm font-semibold text-gray-800 dark:text-white/90">Create your account</h1>
      <p className="mb-8 text-sm text-gray-500 dark:text-gray-400">Set up projects and invite your team in minutes.</p>
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-5" noValidate>
        {error && (
          <div role="alert" className="rounded-lg bg-error-50 px-4 py-3 text-sm text-error-600 dark:bg-error-500/15">
            {error}
          </div>
        )}
        <div>
          <Label htmlFor="fullName">Full name</Label>
          <Input id="fullName" autoComplete="name" placeholder="Ada Lovelace" error={!!errors.fullName}
            {...register("fullName", { required: "Full name is required" })} />
          <FieldError message={errors.fullName?.message} />
        </div>
        <div>
          <Label htmlFor="username">Username</Label>
          <Input id="username" autoComplete="username" placeholder="ada" error={!!errors.username}
            {...register("username", {
              required: "Username is required",
              pattern: { value: /^[A-Za-z0-9_.-]{3,50}$/, message: "3-50 letters, digits, '.', '_' or '-'" },
            })} />
          <FieldError message={errors.username?.message} />
        </div>
        <div>
          <Label htmlFor="email">Email</Label>
          <Input id="email" type="email" autoComplete="email" placeholder="you@company.com" error={!!errors.email}
            {...register("email", { required: "Email is required" })} />
          <FieldError message={errors.email?.message} />
        </div>
        <div>
          <Label htmlFor="password">Password</Label>
          <PasswordInput id="password" autoComplete="new-password" placeholder="At least 8 characters"
            error={!!errors.password}
            {...register("password", {
              required: "Password is required",
              minLength: { value: 8, message: "At least 8 characters" },
            })} />
          <FieldError message={errors.password?.message} />
        </div>
        <Button className="w-full" size="sm" type="submit" disabled={isSubmitting}>
          {isSubmitting ? "Creating account…" : "Create account"}
        </Button>
      </form>
      <p className="mt-5 text-sm text-gray-700 dark:text-gray-400">
        Already have an account?{" "}
        <Link to="/signin" className="text-brand-500 hover:text-brand-600 dark:text-brand-400">
          Sign in
        </Link>
      </p>
    </div>
  );
}
