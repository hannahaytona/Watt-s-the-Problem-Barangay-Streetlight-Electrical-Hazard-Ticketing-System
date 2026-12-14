package ph.barangay.wattstheproblem.web;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ph.barangay.wattstheproblem.inventory.AddPartForm;
import ph.barangay.wattstheproblem.inventory.EditPartForm;
import ph.barangay.wattstheproblem.inventory.InventoryCategory;
import ph.barangay.wattstheproblem.inventory.InventoryItem;
import ph.barangay.wattstheproblem.inventory.InventoryRow;
import ph.barangay.wattstheproblem.inventory.InventoryService;
import ph.barangay.wattstheproblem.inventory.StockAdjustmentForm;

import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.TreeSet;

@Controller
public class InventoryController {

    private static final int PAGE_SIZE = 8;

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/inventory")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String category,
                       @RequestParam(required = false) String level,
                       @RequestParam(required = false) Integer page,
                       HttpSession session, Model model) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        populateInventoryModel(model, session, accountId, q, category, level, page);
        return "workspace";
    }

    @PostMapping("/inventory/stock-in")
    public String stockIn(@Valid @ModelAttribute("stockInForm") StockAdjustmentForm form,
                          BindingResult bindingResult, HttpSession session, Model model,
                          RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        if (!bindingResult.hasErrors()) {
            try {
                InventoryItem item = inventoryService.stockIn(form.getItemId(), accountId,
                        form.getQuantity(), form.getNote());
                redirectAttributes.addFlashAttribute("successMessage",
                        "Stock In recorded for " + item.getName() + ".");
                return "redirect:/inventory";
            } catch (IllegalArgumentException | NoSuchElementException exception) {
                bindingResult.rejectValue("itemId", "invalid.item", exception.getMessage());
            }
        }
        populateInventoryModel(model, session, accountId, null, null, null, 1);
        model.addAttribute("stockInForm", form);
        model.addAttribute("stockInModalOpen", true);
        return "workspace";
    }

    @PostMapping("/inventory/stock-out")
    public String stockOut(@Valid @ModelAttribute("stockOutForm") StockAdjustmentForm form,
                           BindingResult bindingResult, HttpSession session, Model model,
                           RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        if (!bindingResult.hasErrors()) {
            try {
                InventoryItem item = inventoryService.stockOut(form.getItemId(), accountId,
                        form.getQuantity(), form.getNote());
                redirectAttributes.addFlashAttribute("successMessage",
                        "Stock Out recorded for " + item.getName() + ".");
                return "redirect:/inventory";
            } catch (NoSuchElementException exception) {
                bindingResult.rejectValue("itemId", "invalid.item", exception.getMessage());
            } catch (IllegalArgumentException exception) {
                if ("Not enough stock".equals(exception.getMessage())) {
                    bindingResult.rejectValue("quantity", "not.enough.stock", "Not enough stock");
                } else {
                    bindingResult.rejectValue("quantity", "invalid.quantity", exception.getMessage());
                }
            }
        }
        populateInventoryModel(model, session, accountId, null, null, null, 1);
        model.addAttribute("stockOutForm", form);
        model.addAttribute("stockOutModalOpen", true);
        return "workspace";
    }

    @PostMapping("/inventory/create")
    public String create(@Valid @ModelAttribute("addPartForm") AddPartForm form,
                         BindingResult bindingResult, HttpSession session, Model model,
                         RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        if (!bindingResult.hasErrors()) {
            rejectInvalidCategory(form.getCategory(), "category", bindingResult);
            if (!bindingResult.hasErrors() && categoryNeedsName(form.getCategory())
                    && isBlank(form.getOtherCategory())) {
                bindingResult.rejectValue("otherCategory", "required.category.name",
                        "Enter a category name.");
            }
        }
        if (!bindingResult.hasErrors()) {
            try {
                InventoryItem item = inventoryService.create(accountId, form);
                redirectAttributes.addFlashAttribute("successMessage", item.getName() + " added to inventory.");
                return "redirect:/inventory";
            } catch (IllegalArgumentException exception) {
                if ("Enter a category name.".equals(exception.getMessage())) {
                    bindingResult.rejectValue("otherCategory", "required.category.name", exception.getMessage());
                } else {
                    bindingResult.rejectValue("category", "invalid.category", exception.getMessage());
                }
            } catch (IllegalStateException exception) {
                bindingResult.rejectValue("category", "sku.generation", exception.getMessage());
            }
        }
        populateInventoryModel(model, session, accountId, null, null, null, 1);
        model.addAttribute("addPartForm", form);
        model.addAttribute("addPartModalOpen", true);
        return "workspace";
    }

    @PostMapping("/inventory/{itemId}/edit")
    public String edit(@PathVariable Long itemId,
                       @Valid @ModelAttribute("editPartForm") EditPartForm form,
                       BindingResult bindingResult, HttpSession session, Model model,
                       RedirectAttributes redirectAttributes) {
        Long accountId = authenticatedAccount(session);
        if (accountId == null) {
            return "redirect:/login";
        }
        InventoryItem item = requireOwnedItem(itemId, accountId);
        if (!bindingResult.hasErrors()) {
            rejectInvalidCategory(form.getCategory(), "category", bindingResult);
            if (!bindingResult.hasErrors() && categoryNeedsName(form.getCategory())
                    && isBlank(form.getOtherCategory())) {
                bindingResult.rejectValue("otherCategory", "required.category.name",
                        "Enter a category name.");
            }
        }
        if (!bindingResult.hasErrors()) {
            try {
                inventoryService.update(itemId, accountId, form);
                redirectAttributes.addFlashAttribute("successMessage", form.getName().trim() + " updated.");
                return "redirect:/inventory";
            } catch (NoSuchElementException exception) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            } catch (IllegalArgumentException exception) {
                if ("Enter a category name.".equals(exception.getMessage())) {
                    bindingResult.rejectValue("otherCategory", "required.category.name", exception.getMessage());
                } else {
                    bindingResult.rejectValue("category", "invalid.category", exception.getMessage());
                }
            }
        }
        populateInventoryModel(model, session, accountId, null, null, null, 1);
        model.addAttribute("editPartForm", form);
        model.addAttribute("editingItemId", itemId);
        model.addAttribute("editingItemSku", item.getSku());
        model.addAttribute("editPartModalOpen", true);
        return "workspace";
    }

    private void populateInventoryModel(Model model, HttpSession session, Long accountId,
                                        String q, String category, String level, Integer page) {
        List<InventoryItem> allItems = inventoryService.listItems(accountId);
        String query = q == null || q.isBlank() ? null : q.trim().toLowerCase(Locale.ROOT);
        String selectedCategory = category == null || category.isBlank() ? null : category.trim();
        String selectedLevel = normalizeLevel(level);

        List<InventoryItem> filtered = allItems.stream()
                .filter(item -> query == null
                        || item.getName().toLowerCase(Locale.ROOT).contains(query)
                        || item.getSku().toLowerCase(Locale.ROOT).contains(query))
                .filter(item -> selectedCategory == null
                        || item.getCategory().equalsIgnoreCase(selectedCategory))
                .filter(item -> matchesLevel(item, selectedLevel))
                .toList();

        int total = filtered.size();
        int totalPages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int pageNumber = Math.min(Math.max(page == null ? 1 : page, 1), totalPages);
        int fromIndex = (pageNumber - 1) * PAGE_SIZE;
        int toIndex = Math.min(fromIndex + PAGE_SIZE, total);
        List<InventoryRow> rows = filtered.subList(fromIndex, toIndex).stream()
                .map(InventoryRow::from)
                .toList();

        TreeSet<String> categorySet = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        allItems.forEach(item -> categorySet.add(item.getCategory()));

        model.addAttribute("activePage", "inventory");
        model.addAttribute("pageTitle", "Inventory");
        model.addAttribute("contactName", session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME));
        model.addAttribute("inventoryRows", rows);
        model.addAttribute("inventoryItemsAll", allItems);
        model.addAttribute("inventoryCategories", List.copyOf(categorySet));
        model.addAttribute("inventoryCategoryOptions", InventoryCategory.labels());
        model.addAttribute("query", q == null ? "" : q);
        model.addAttribute("categoryFilter", selectedCategory == null ? "" : selectedCategory);
        model.addAttribute("levelFilter", selectedLevel == null ? "" : selectedLevel);
        model.addAttribute("pageNumber", pageNumber);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("inventoryTotal", total);
        model.addAttribute("showingFrom", total == 0 ? 0 : fromIndex + 1);
        model.addAttribute("showingTo", toIndex);
        model.addAttribute("trackedParts", allItems.size());
        model.addAttribute("lowStockCount", allItems.stream()
                .filter(item -> item.getQuantity() > 0 && item.getQuantity() <= item.getReorderLevel())
                .count());
        model.addAttribute("outOfStockCount", allItems.stream()
                .filter(item -> item.getQuantity() == 0)
                .count());
        if (!model.containsAttribute("stockInForm")) {
            model.addAttribute("stockInForm", new StockAdjustmentForm());
        }
        if (!model.containsAttribute("stockOutForm")) {
            model.addAttribute("stockOutForm", new StockAdjustmentForm());
        }
        if (!model.containsAttribute("addPartForm")) {
            model.addAttribute("addPartForm", new AddPartForm());
        }
        if (!model.containsAttribute("editPartForm")) {
            model.addAttribute("editPartForm", new EditPartForm());
        }
        if (!model.containsAttribute("editingItemId")) {
            model.addAttribute("editingItemId", 0L);
        }
        if (!model.containsAttribute("editingItemSku")) {
            model.addAttribute("editingItemSku", "");
        }
    }

    private boolean matchesLevel(InventoryItem item, String level) {
        if (level == null) {
            return true;
        }
        return switch (level) {
            case "in" -> item.getQuantity() > item.getReorderLevel();
            case "low" -> item.getQuantity() > 0 && item.getQuantity() <= item.getReorderLevel();
            case "out" -> item.getQuantity() == 0;
            default -> true;
        };
    }

    private String normalizeLevel(String level) {
        if (level == null) {
            return null;
        }
        return switch (level) {
            case "in", "low", "out" -> level;
            default -> null;
        };
    }

    private void rejectInvalidCategory(String category, String field, BindingResult bindingResult) {
        if (InventoryCategory.fromLabel(category) == null) {
            bindingResult.rejectValue(field, "invalid.category", "Choose a category.");
        }
    }

    private boolean categoryNeedsName(String category) {
        return InventoryCategory.OTHER.getLabel().equalsIgnoreCase(category);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private InventoryItem requireOwnedItem(Long itemId, Long accountId) {
        try {
            return inventoryService.requireOwnedItem(itemId, accountId);
        } catch (NoSuchElementException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private Long authenticatedAccount(HttpSession session) {
        Object name = session.getAttribute(DashboardController.AUTHENTICATED_CONTACT_NAME);
        Object accountId = session.getAttribute(DashboardController.AUTHENTICATED_ACCOUNT_ID);
        return name instanceof String contact && !contact.isBlank() && accountId instanceof Long id ? id : null;
    }
}
