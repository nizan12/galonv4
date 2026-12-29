import React from 'react';
import ReactDOM from 'react-dom/client';
import './index.css';
import App from './App';

// Ignore synthetic keydown events (e.g. browser autofill) that lack event.key
if (typeof window !== 'undefined') {
  window.addEventListener(
    'keydown',
    (event) => {
      if (typeof event.key !== 'string') {
        event.stopImmediatePropagation();
      }
    },
    true
  );
}

const rootElement = document.getElementById('root');
if (!rootElement) {
  throw new Error("Could not find root element to mount to");
}

const root = ReactDOM.createRoot(rootElement);
root.render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
);
