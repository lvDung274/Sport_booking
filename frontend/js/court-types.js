const COURT_TYPES = [
    { id: 1, label: "Bóng đá" },
    { id: 2, label: "Cầu lông" },
    { id: 3, label: "Pickleball" },
    { id: 4, label: "Bóng bàn" },
    { id: 5, label: "Bóng rổ" },
    { id: 6, label: "Bóng chuyền" },
    { id: 7, label: "Tennis" },
    { id: 8, label: "Bơi lội" },
];

function populateCourtTypeSelect(selectEl, options = {}) {
    if (!selectEl) return;

    const {
        includeAll = false,
        allLabel = "Tất cả",
        placeholder = null,
    } = options;

    const previousValue = selectEl.value;
    selectEl.innerHTML = "";

    if (placeholder !== null) {
        const placeholderOption = document.createElement("option");
        placeholderOption.value = "";
        placeholderOption.textContent = placeholder;
        placeholderOption.disabled = true;
        placeholderOption.selected = true;
        selectEl.appendChild(placeholderOption);
    }

    if (includeAll) {
        const allOption = document.createElement("option");
        allOption.value = "all";
        allOption.textContent = allLabel;
        selectEl.appendChild(allOption);
    }

    COURT_TYPES.forEach(({ id, label }) => {
        const option = document.createElement("option");
        option.value = String(id);
        option.textContent = label;
        selectEl.appendChild(option);
    });

    if (previousValue && [...selectEl.options].some((opt) => opt.value === previousValue)) {
        selectEl.value = previousValue;
    }
}
