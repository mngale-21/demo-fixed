(function () {
    'use strict';
    function initAi() {
        const launcher = document.querySelector('[data-ai-launcher]');
        const panel = document.querySelector('[data-ai-panel]');
        const form = document.querySelector('[data-ai-form]');
        const input = document.querySelector('[data-ai-input]');
        const messages = document.querySelector('[data-ai-messages]');
        if (!launcher || !panel || !form || !input || !messages) return;
        const history = [];
        const addMessage = (role, content) => {
            const item = document.createElement('div');
            item.className = 'ai-message ' + role;
            item.textContent = content;
            messages.appendChild(item);
            messages.scrollTop = messages.scrollHeight;
            return item;
        };
        const openPanel = () => { panel.classList.add('open'); input.focus(); };
        launcher.addEventListener('click', () => { panel.classList.toggle('open'); if (panel.classList.contains('open')) input.focus(); });
        document.querySelectorAll('[data-ai-open]').forEach((button) => button.addEventListener('click', openPanel));
        panel.querySelector('[data-ai-close]')?.addEventListener('click', () => panel.classList.remove('open'));
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const text = input.value.trim();
            if (!text) return;
            input.value = '';
            addMessage('user', text);
            history.push({ role: 'user', content: text });
            const typing = addMessage('typing', 'Thinking…');
            try {
                const response = await fetch('/api/chat', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ messages: history }) });
                const payload = await response.json();
                typing.remove();
                const reply = payload.reply || 'AI haikurudisha jibu kwa sasa.';
                addMessage('assistant', reply);
                history.push({ role: 'assistant', content: reply });
            } catch (error) {
                typing.remove();
                addMessage('assistant', 'Kuna tatizo la mawasiliano. Jaribu tena.');
            }
        });
    }
    window.addEventListener('DOMContentLoaded', initAi);
})();
