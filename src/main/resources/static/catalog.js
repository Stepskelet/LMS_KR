const search = document.querySelector('#searchInput');
const cards = [...document.querySelectorAll('.card')];
const filters = [...document.querySelectorAll('[data-filter]')];
let filter = 'all';
function refresh() {
    const query = search.value.trim().toLocaleLowerCase('ru');
    let count = 0;
    for (const card of cards) {
        const match = card.querySelector('.about').textContent.toLocaleLowerCase('ru').includes(query);
        card.hidden = !match || (filter !== 'all' && card.dataset.state !== filter);
        if (!card.hidden) count++;
    }
    document.querySelector('#count').textContent = count;
    document.querySelector('#empty').hidden = count !== 0;
}
search.addEventListener('input', refresh);
for (const button of filters) {
    button.addEventListener('click', () => {
        filter = button.dataset.filter;
        filters.forEach(x => x.setAttribute('aria-pressed', String(x === button)));
        refresh();
    });
}
refresh();
