import PageMeta from "../../components/common/PageMeta";
import AuthLayout from "./AuthPageLayout";
import SignUpForm from "../../components/auth/SignUpForm";

export default function SignUp() {
  return (
    <>
      <PageMeta
        title="Sign up | CollabSync"
        description="CollabSync: real-time project and task collaboration"
      />
      <AuthLayout>
        <SignUpForm />
      </AuthLayout>
    </>
  );
}
