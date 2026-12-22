import { apiGet, apiPatch, apiPost, apiPut } from '../../../shared/services/apiClient';
import type {
  AccountMovementItem,
  AccountPaymentResponse,
  CreateCustomerPayload,
  CreateSupplierPayload,
  CustomerItem,
  RegisterAccountPaymentPayload,
  SupplierItem,
  UpdateCustomerPayload,
  UpdateSupplierPayload,
} from '../types/contacts.types';

export const contactsService = {
  // --- Clientes y Cuenta Corriente (/api/v1/clientes) ---
  listCustomers: (params?: { q?: string; soloConDeuda?: boolean; includeHidden?: boolean }) => {
    const qs = new URLSearchParams();
    if (params?.q) qs.set('q', params.q);
    if (params?.soloConDeuda) qs.set('soloConDeuda', 'true');
    if (params?.includeHidden) qs.set('includeHidden', 'true');
    const queryString = qs.toString();
    return apiGet<CustomerItem[]>(
      queryString ? `/api/v1/clientes?${queryString}` : '/api/v1/clientes'
    );
  },

  getCustomer: (id: number) => apiGet<CustomerItem>(`/api/v1/clientes/${id}`),

  createCustomer: (payload: CreateCustomerPayload) =>
    apiPost<CustomerItem>('/api/v1/clientes', payload),

  updateCustomer: (id: number, payload: UpdateCustomerPayload) =>
    apiPut<CustomerItem>(`/api/v1/clientes/${id}`, payload),

  deactivateCustomer: (id: number) =>
    apiPatch<CustomerItem>(`/api/v1/clientes/${id}/deactivate`),

  listCustomerMovements: (customerId: number) =>
    apiGet<AccountMovementItem[]>(`/api/v1/clientes/${customerId}/movimientos`),

  registerCustomerPayment: (customerId: number, payload: RegisterAccountPaymentPayload) =>
    apiPost<AccountPaymentResponse>(`/api/v1/clientes/${customerId}/pagos`, payload),

  // --- Proveedores (/api/v1/proveedores) ---
  listSuppliers: (params?: { q?: string; includeHidden?: boolean }) => {
    const qs = new URLSearchParams();
    if (params?.q) qs.set('q', params.q);
    if (params?.includeHidden) qs.set('includeHidden', 'true');
    const queryString = qs.toString();
    return apiGet<SupplierItem[]>(
      queryString ? `/api/v1/proveedores?${queryString}` : '/api/v1/proveedores'
    );
  },

  getSupplier: (id: number) => apiGet<SupplierItem>(`/api/v1/proveedores/${id}`),

  createSupplier: (payload: CreateSupplierPayload) =>
    apiPost<SupplierItem>('/api/v1/proveedores', payload),

  updateSupplier: (id: number, payload: UpdateSupplierPayload) =>
    apiPut<SupplierItem>(`/api/v1/proveedores/${id}`, payload),

  deactivateSupplier: (id: number) =>
    apiPatch<SupplierItem>(`/api/v1/proveedores/${id}/deactivate`),
};
