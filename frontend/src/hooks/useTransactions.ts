import { useInfiniteQuery } from '@tanstack/react-query';
import { fetchTransactions } from '../api/transactions';
import type { TransactionFilter, TransactionType, TransactionListResponse } from '../types/transaction';

const filterToType: Record<TransactionFilter, TransactionType | undefined> = {
  all: undefined,
  sales: 'ORDER',
  balance_payments: 'PAYIN',
  payouts: 'PAYOUT',
  other: 'OTHER',
};

export function useTransactions(supplierId: number, filter: TransactionFilter) {
  const type = filterToType[filter];

  return useInfiniteQuery<TransactionListResponse>({
    queryKey: ['transactions', supplierId, filter],
    queryFn: ({ signal, pageParam }) =>
      fetchTransactions({ supplierId, type, page: pageParam as number, signal }),
    initialPageParam: 0,
    getNextPageParam: (lastPage) => (lastPage.hasNext ? lastPage.page + 1 : undefined),
    refetchOnWindowFocus: false,
  });
}
