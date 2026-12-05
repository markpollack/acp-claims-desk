import { Middleware } from '@reduxjs/toolkit';

type FieldError = { field?: string; objectName?: string; message?: string };
type ErrorData = { message?: string; fieldErrors?: FieldError[] };
type ActionWithError = { type: string; error?: { message?: string; response?: { data?: ErrorData } } };

const getErrorMessage = (errorData: ErrorData) => {
  let { message } = errorData;
  if (errorData.fieldErrors) {
    errorData.fieldErrors.forEach(fErr => {
      message += `\nfield: ${fErr.field}, Object: ${fErr.objectName}, message: ${fErr.message}\n`;
    });
  }
  return message;
};

const errorMiddleware: Middleware = () => next => (action: unknown) => {
  /**
   *
   * The error middleware serves to log error messages from dispatch
   * It need not run in production
   */
  if (DEVELOPMENT) {
    const { type, error } = action as ActionWithError;
    if (error) {
      console.error(`${type} caught at middleware with reason: ${JSON.stringify(error.message)}.`);
      if (error.response?.data) {
        const message = getErrorMessage(error.response.data);
        console.error(`Actual cause: ${message}`);
      }
    }
  }
  // Dispatch initial action
  return next(action);
};

export default errorMiddleware;
