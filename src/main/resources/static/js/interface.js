function atualizarNavegacao() {
    const links = [...document.querySelectorAll('[data-nav]')];
    const corresponde = link => link.dataset.nav === '/'
        ? location.pathname === '/'
        : location.pathname === link.dataset.nav || location.pathname.startsWith(link.dataset.nav + '/');
    const atual = links.filter(corresponde).sort((a, b) => b.dataset.nav.length - a.dataset.nav.length)[0];
    links.forEach(link => {
        const ativo = link === atual;
        link.classList.toggle('active', ativo);
        if (ativo) link.setAttribute('aria-current', 'page');
        else link.removeAttribute('aria-current');
    });
}

function prepararInterface(container = document) {
    if (container.id === 'main') document.querySelector('[data-account-menu]:popover-open')?.hidePopover();
    atualizarNavegacao();
    container.querySelectorAll('input[required], textarea[required]').forEach(campo => {
        if (campo.dataset.validacaoPronta) return;
        campo.dataset.validacaoPronta = 'true';
        campo.addEventListener('input', () => {
            campo.setCustomValidity(campo.value.trim() ? '' : 'Preencha este campo. Espaços em branco não são válidos.');
        });
    });
    container.querySelectorAll('[maxlength]').forEach(campo => {
        if (campo.closest('.filter-body')) return;
        if (campo.dataset.contadorPronto) return;
        campo.dataset.contadorPronto = 'true';
        const contador = document.createElement('p');
        contador.className = 'field-hint';
        const atualizar = () => contador.textContent = `${campo.value.length} / ${campo.maxLength} caracteres`;
        campo.closest('.relative')?.after(contador);
        campo.addEventListener('input', atualizar);
        atualizar();
    });
    container.querySelectorAll('.searchable-select-container').forEach(seletor => {
        if (seletor.dataset.tecladoPronto) return;
        seletor.dataset.tecladoPronto = 'true';
        const trigger = seletor.querySelector('.custom-select-trigger');
        const dropdown = seletor.querySelector('.custom-select-dropdown');
        const busca = dropdown.querySelector('input');
        const lista = seletor.querySelector('.options-list');
        lista.setAttribute('role', 'listbox');
        const prepararOpcoes = () => lista.querySelectorAll('li[data-value]').forEach(item => {
            item.tabIndex = -1;
            item.setAttribute('role', 'option');
        });
        new MutationObserver(prepararOpcoes).observe(lista, { childList: true });
        new MutationObserver(() => trigger.setAttribute('aria-expanded', String(!dropdown.classList.contains('hidden'))))
            .observe(dropdown, { attributes: true, attributeFilter: ['class'] });
        trigger.addEventListener('keydown', event => {
            if (event.target !== trigger) return;
            if (['Enter', ' ', 'ArrowDown'].includes(event.key)) {
                event.preventDefault();
                if (dropdown.classList.contains('hidden')) trigger.click();
                else lista.querySelector('li[data-value]')?.focus();
            }
        });
        dropdown.addEventListener('keydown', event => {
            const opcoes = [...lista.querySelectorAll('li[data-value]')];
            const posicao = opcoes.indexOf(document.activeElement);
            if (event.key === 'Escape') {
                event.preventDefault();
                dropdown.classList.add('hidden');
                trigger.focus();
            } else if (event.key === 'ArrowDown' && opcoes.length) {
                event.preventDefault();
                opcoes[(posicao + 1) % opcoes.length].focus();
            } else if (event.key === 'ArrowUp' && opcoes.length) {
                event.preventDefault();
                opcoes[(posicao + opcoes.length - 1) % opcoes.length].focus();
            } else if (event.key === 'Enter') {
                event.preventDefault();
                (opcoes[posicao] || opcoes[0])?.click();
                trigger.focus();
            }
        });
        lista.addEventListener('click', event => {
            if (!event.target.closest('li[data-value]')) return;
            trigger.removeAttribute('aria-invalid');
            seletor.querySelector('.client-error')?.remove();
            trigger.focus();
        });
        const botaoBusca = seletor.querySelector('[data-search-toggle]');
        const painelBusca = seletor.querySelector('[data-search-panel]');
        botaoBusca.addEventListener('click', () => {
            painelBusca.hidden = false;
            botaoBusca.hidden = true;
            busca.focus();
        });
        seletor.querySelector('[data-search-close]').addEventListener('click', () => {
            painelBusca.hidden = true;
            botaoBusca.hidden = false;
            busca.value = '';
            busca.dispatchEvent(new Event('carregar-opcoes', { bubbles: true }));
            botaoBusca.focus();
        });
        prepararOpcoes();
    });
    const painelRegistro = container.matches?.('[data-record-details]') ? container : container.querySelector('[data-record-details]');
    const dialogoRegistro = painelRegistro?.closest('[data-record-dialog]');
    if (dialogoRegistro && !dialogoRegistro.open) dialogoRegistro.showModal();
    const erro = container.querySelector('.alert-error');
    if (erro) erro.focus({ preventScroll: false });
    requestAnimationFrame(atualizarNavegacao);
}

document.addEventListener('submit', event => {
    const form = event.target;
    if (!form.matches('form[data-validate]')) return;
    let primeiroErro = null;
    form.querySelectorAll('.hidden-select-input[data-required=true]').forEach(campo => {
        const seletor = campo.closest('.searchable-select-container');
        seletor.querySelector('.client-error')?.remove();
        const trigger = seletor.querySelector('.custom-select-trigger');
        if (!/^[1-9]\d*$/.test(campo.value)) {
            const mensagem = document.createElement('p');
            mensagem.className = 'client-error';
            mensagem.setAttribute('role', 'alert');
            mensagem.textContent = 'Selecione uma opção da lista.';
            seletor.append(mensagem);
            trigger.setAttribute('aria-invalid', 'true');
            primeiroErro ||= trigger;
        }
    });
    if (primeiroErro) {
        event.preventDefault();
        event.stopImmediatePropagation();
        primeiroErro.focus();
    }
}, true);

document.addEventListener('DOMContentLoaded', () => {
    prepararInterface();
    if (typeof htmx !== 'undefined') htmx.onLoad(container => prepararInterface(container));
});
window.addEventListener('popstate', () => requestAnimationFrame(atualizarNavegacao));

document.body.addEventListener('htmx:after:request', (event) => {
    const method = event.detail?.ctx?.request?.method;
    if (method && method.toUpperCase() !== 'GET') {
        document.body.dispatchEvent(new Event('atualizarPendentes'));
    }
});

document.addEventListener('click', async (event) => {
    const button = event.target.closest('[data-motivo]');
    if (!button || button.disabled) return;
    const form = button.closest('form');
    const field = form.querySelector('[name="justificativa"]');
    const recusar = button.dataset.motivo === 'recusar';
    button.disabled = true;
    try {
        const result = await Swal.fire({
            title: recusar ? 'Recusar solicitação' : 'Solicitar informação',
            input: 'textarea',
            inputLabel: recusar ? 'Qual é o motivo da recusa?' : 'Qual informação você precisa?',
            inputPlaceholder: recusar ? 'Informe o motivo' : 'Escreva sua pergunta para o funcionário',
            inputValue: field.value,
            inputAttributes: { maxlength: '5000', 'aria-required': 'true' },
            showCancelButton: true,
            confirmButtonText: recusar ? 'Recusar' : 'Deixar pendente',
            cancelButtonText: 'Cancelar',
            confirmButtonColor: recusar ? '#a45256' : '#506f88',
            inputValidator: value => {
                if (!value || !value.trim()) return 'Preencha o campo para continuar.';
                if (value.length > 5000) return 'Use até 5000 caracteres.';
            }
        });
        if (result.isConfirmed && form.isConnected) {
            field.value = result.value.trim();
            form.requestSubmit();
        }
    } finally {
        button.disabled = false;
    }
});


document.addEventListener('click', event => {
    const button = event.target.closest('[data-password-toggle]');
    if (!button) return;
    const input = document.getElementById(button.dataset.passwordToggle);
    if (!input) return;
    const mostrar = input.type === 'password';
    input.type = mostrar ? 'text' : 'password';
    button.setAttribute('aria-pressed', String(mostrar));
    button.setAttribute('aria-label', mostrar ? 'Ocultar senha' : 'Mostrar senha');
});

document.addEventListener('click', event => {
    const fechar = event.target.closest('[data-close-record]');
    if (fechar) {
        fechar.closest('dialog')?.close();
        return;
    }
    const linha = event.target.closest('[data-record-row]');
    if (linha && !event.target.closest('a, button, input, select, textarea') && !window.getSelection()?.toString()) {
        const link = linha.querySelector('.record-row-link');
        link?.focus();
        link?.click();
        return;
    }
    if (event.target.matches('[data-record-dialog]')) {
        const limites = event.target.getBoundingClientRect();
        if (event.clientX < limites.left || event.clientX > limites.right || event.clientY < limites.top || event.clientY > limites.bottom) {
            event.target.close();
        }
    }
});

document.addEventListener('toggle', event => {
    if (!event.target.matches('[data-account-menu]')) return;
    document.querySelector('[data-account-trigger]')?.setAttribute('aria-expanded', String(event.newState === 'open'));
}, true);

document.addEventListener('keydown', event => {
    const trigger = event.target.closest('[data-account-trigger]');
    const menu = document.querySelector('[data-account-menu]');
    if (!menu) return;
    const opcoes = [...menu.querySelectorAll('[data-account-option]')];
    if (trigger && ['ArrowDown', 'ArrowUp'].includes(event.key)) {
        event.preventDefault();
        menu.showPopover();
        (event.key === 'ArrowDown' ? opcoes[0] : opcoes.at(-1))?.focus();
    } else if (menu.contains(event.target) && ['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key)) {
        event.preventDefault();
        const atual = opcoes.indexOf(document.activeElement);
        const proxima = event.key === 'Home' ? 0 : event.key === 'End' ? opcoes.length - 1
            : (atual + (event.key === 'ArrowDown' ? 1 : -1) + opcoes.length) % opcoes.length;
        opcoes[proxima]?.focus();
    }
});
