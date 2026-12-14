# BillForge frontend

Run these once in the folder that contains BillForgue_Backend (Node 20 or newer):

    npm create vite@latest frontend -- --template react-ts
    cd frontend
    npm install
    npm install axios react-router-dom tailwindcss @tailwindcss/vite

Then:
1. Delete the generated `src` folder and paste the `src` folder from this zip.
2. Replace `vite.config.ts` with the one from this zip.
3. Start the backend (port 8080), then run `npm run dev` and open http://localhost:5173

If a screen shows a blank field or "undefined", a field name in your backend DTO differs
from the one used here. Open the browser DevTools > Network tab, look at the response,
and rename the field in the matching file under src/pages.
