import { router } from "./_core/trpc";
import { systemRouter } from "./_core/systemRouter";
import { authRouter } from "./auth/router";

export const appRouter = router({ system: systemRouter, auth: authRouter });
export type AppRouter = typeof appRouter;
