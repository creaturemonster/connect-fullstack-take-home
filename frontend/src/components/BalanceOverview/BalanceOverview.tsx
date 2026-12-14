import { useState, useMemo, useCallback } from 'react';
import type { TransactionEntry, TransactionFilter } from '../../types/transaction';
import { useTransactions } from '../../hooks/useTransactions';
import { FilterTabs } from '../FilterTabs/FilterTabs';
import { TransactionsList } from '../TransactionsList/TransactionsList';
import { TransactionDetails } from '../TransactionDetails/TransactionDetails';
import styles from './BalanceOverview.module.css';

type BalanceOverviewProps = {
  supplierId: number;
};

export function BalanceOverview({ supplierId }: BalanceOverviewProps) {
  const [filter, setFilter] = useState<TransactionFilter>('all');
  const [selectedTransaction, setSelectedTransaction] = useState<TransactionEntry | null>(null);

  const {
    data, isLoading, isError, refetch,
    hasNextPage, fetchNextPage, isFetchingNextPage,
  } = useTransactions(supplierId, filter);

  const transactions = useMemo(
    () => data?.pages.flatMap((page) => page.transactions) ?? [],
    [data],
  );

  const handleTransactionClick = useCallback((tx: TransactionEntry) => {
    setSelectedTransaction(tx);
  }, []);

  const handleCloseDetails = useCallback(() => {
    setSelectedTransaction(null);
  }, []);

  return (
    <div className={styles.container}>
      <h1 className={styles.heading}>Balance Overview</h1>

      <FilterTabs activeFilter={filter} onFilterChange={setFilter} />

      {isLoading && (
        <div className={styles.state} role="status" aria-live="polite">Loading transactions...</div>
      )}

      {isError && (
        <div className={styles.state} role="alert">
          <p>Transactions could not be loaded.</p>
          <button type="button" onClick={() => refetch()}>Retry</button>
        </div>
      )}

      {!isLoading && !isError && transactions.length === 0 && (
        <div className={styles.state} role="status">No transactions match this filter.</div>
      )}

      {!isLoading && !isError && transactions.length > 0 && (
        <TransactionsList
          transactions={transactions}
          onTransactionClick={handleTransactionClick}
        />
      )}

      {!isLoading && !isError && hasNextPage && (
        <button
          type="button"
          className={styles.loadMore}
          onClick={() => fetchNextPage()}
          disabled={isFetchingNextPage}
        >
          {isFetchingNextPage ? 'Loading...' : 'Load more'}
        </button>
      )}

      {selectedTransaction && (
        <TransactionDetails
          transaction={selectedTransaction}
          onClose={handleCloseDetails}
        />
      )}
    </div>
  );
}
