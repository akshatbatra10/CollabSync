import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { AxiosError, AxiosHeaders } from "axios";
import { describe, expect, it, vi } from "vitest";
import { AuthContext, type AuthState } from "../../context/auth";
import SignInForm from "./SignInForm";

function renderForm(login: AuthState["login"]) {
  const auth: AuthState = { user: null, token: null, loading: false, login, signup: vi.fn(), logout: vi.fn() };
  render(
    <AuthContext.Provider value={auth}>
      <MemoryRouter initialEntries={["/signin"]}>
        <Routes>
          <Route path="/signin" element={<SignInForm />} />
          <Route path="/" element={<p>Projects home</p>} />
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>
  );
}

describe("SignInForm", () => {
  it("validates required fields before calling the API", async () => {
    const login = vi.fn();
    renderForm(login);
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    expect(await screen.findByText("Email is required")).toBeInTheDocument();
    expect(login).not.toHaveBeenCalled();
  });

  it("signs in and goes to the projects page", async () => {
    const login = vi.fn().mockResolvedValue(undefined);
    renderForm(login);
    await userEvent.type(screen.getByLabelText("Email"), "ada@example.com");
    await userEvent.type(screen.getByLabelText("Password"), "secret-pass");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    expect(login).toHaveBeenCalledWith("ada@example.com", "secret-pass");
    expect(await screen.findByText("Projects home")).toBeInTheDocument();
  });

  it("shows the server's error message", async () => {
    const error = new AxiosError("fail", "ERR", undefined, undefined, {
      status: 401,
      data: { detail: "Invalid email or password" },
      statusText: "",
      headers: {},
      config: { headers: new AxiosHeaders() },
    });
    renderForm(vi.fn().mockRejectedValue(error));
    await userEvent.type(screen.getByLabelText("Email"), "ada@example.com");
    await userEvent.type(screen.getByLabelText("Password"), "wrong");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Invalid email or password");
  });
});
