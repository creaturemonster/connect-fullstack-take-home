import { BalanceOverview } from './components/BalanceOverview/BalanceOverview';
import './App.css';

const SUPPLIER_ID = 1001;

function App() {
  return (
    <main className="app">
      <BalanceOverview supplierId={SUPPLIER_ID} />
    </main>
  );
}

export default App;
