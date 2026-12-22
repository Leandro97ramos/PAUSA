import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { contactsService } from '../services/contactsService';
import type {
  CreateCustomerPayload,
  CreateSupplierPayload,
  RegisterAccountPaymentPayload,
  UpdateCustomerPayload,
  UpdateSupplierPayload,
} from '../types/contacts.types';

export function useCustomersQuery(
  params?: { q?: string; soloConDeuda?: boolean; includeHidden?: boolean },
  enabled = true
) {
  return useQuery({
    queryKey: ['contacts', 'customers', params ?? {}],
    queryFn: () => contactsService.listCustomers(params),
    enabled,
  });
}

export function useCustomerMovementsQuery(customerId: number | null) {
  return useQuery({
    queryKey: ['contacts', 'customer-movements', customerId],
    queryFn: () => contactsService.listCustomerMovements(customerId!),
    enabled: customerId !== null,
  });
}

export function useSuppliersQuery(
  params?: { q?: string; includeHidden?: boolean },
  enabled = true
) {
  return useQuery({
    queryKey: ['contacts', 'suppliers', params ?? {}],
    queryFn: () => contactsService.listSuppliers(params),
    enabled,
  });
}

export function useContactsMutations() {
  const queryClient = useQueryClient();

  const invalidateContacts = () => {
    void queryClient.invalidateQueries({ queryKey: ['contacts'] });
  };

  const invalidateContactsAndTreasury = () => {
    void queryClient.invalidateQueries({ queryKey: ['contacts'] });
    void queryClient.invalidateQueries({ queryKey: ['treasury'] });
    void queryClient.invalidateQueries({ queryKey: ['shifts'] });
  };

  const createCustomer = useMutation({
    mutationFn: (payload: CreateCustomerPayload) => contactsService.createCustomer(payload),
    onSuccess: invalidateContacts,
  });

  const updateCustomer = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateCustomerPayload }) =>
      contactsService.updateCustomer(id, payload),
    onSuccess: invalidateContacts,
  });

  const deactivateCustomer = useMutation({
    mutationFn: (id: number) => contactsService.deactivateCustomer(id),
    onSuccess: invalidateContacts,
  });

  const registerPayment = useMutation({
    mutationFn: ({
      customerId,
      payload,
    }: {
      customerId: number;
      payload: RegisterAccountPaymentPayload;
    }) => contactsService.registerCustomerPayment(customerId, payload),
    onSuccess: invalidateContactsAndTreasury,
  });

  const createSupplier = useMutation({
    mutationFn: (payload: CreateSupplierPayload) => contactsService.createSupplier(payload),
    onSuccess: invalidateContacts,
  });

  const updateSupplier = useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: UpdateSupplierPayload }) =>
      contactsService.updateSupplier(id, payload),
    onSuccess: invalidateContacts,
  });

  const deactivateSupplier = useMutation({
    mutationFn: (id: number) => contactsService.deactivateSupplier(id),
    onSuccess: invalidateContacts,
  });

  return {
    createCustomer,
    updateCustomer,
    deactivateCustomer,
    registerPayment,
    createSupplier,
    updateSupplier,
    deactivateSupplier,
  };
}
