export interface IPolicyHolder {
  id?: number;
  name?: string;
  email?: string;
  phone?: string | null;
}

export const defaultValue: Readonly<IPolicyHolder> = {};
