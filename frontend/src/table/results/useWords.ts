import { useMemo } from 'react';
import { partArt } from '../../art/Words';
import { useTable, type TableContext } from '../tableContext';

export function useWords(): TableContext {
  const table = useTable();
  return useMemo(() => ({ ...table, artOf: partArt }), [table]);
}
