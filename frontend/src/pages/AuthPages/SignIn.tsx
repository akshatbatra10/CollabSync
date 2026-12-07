import PageMeta from "../../components/common/PageMeta";
import AuthLayout from "./AuthPageLayout";
import SignInForm from "../../components/auth/SignInForm";

export default function SignIn() {
  return (
    <>
      <PageMeta
        title="Sign in | CollabSync"
        description="CollabSync: real-time project and task collaboration"
      />
      <AuthLayout>
        <SignInForm />
      </AuthLayout>
    </>
  );
}
