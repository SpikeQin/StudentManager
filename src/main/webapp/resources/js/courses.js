const filter = document.getElementById('course-filter');
const onlyMine = document.getElementById('only-mine');
function filterSections() {
    const term = filter.value.trim().toLowerCase();
    let count = 0;
    for (const row of document.getElementById('course-rows').rows) {
        const fields = Array.from(row.cells).slice(0, 4).map(cell => cell.textContent.toLowerCase());
        row.hidden = !fields.some(text => text.includes(term))
            || (onlyMine && onlyMine.checked && row.dataset.selected !== 'true');
        if (!row.hidden) count++;
    }
    document.getElementById('no-courses').hidden = count !== 0;
    document.getElementById('section-count').textContent = String(count);
}
if (filter) {
    filter.addEventListener('input', filterSections);
    window.addEventListener('pageshow', filterSections);
}
if (onlyMine) onlyMine.addEventListener('change', filterSections);
