package com.example.pravin_quotation.service;

import com.example.pravin_quotation.dto.BranchCustomerCountDto;
import com.example.pravin_quotation.model.Branch;
import com.example.pravin_quotation.model.Customer;
import com.example.pravin_quotation.model.Quotation;
import com.example.pravin_quotation.repository.BranchRepository;
import com.example.pravin_quotation.repository.CustomerRepository;
import com.example.pravin_quotation.repository.QuotationRepository;
import com.example.pravin_quotation.util.CustomerValidationUtils;
import com.example.pravin_quotation.util.TitleCaseUtils;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final BranchRepository branchRepository;
    private final QuotationRepository quotationRepository;

    public CustomerService(
            CustomerRepository customerRepository,
            BranchRepository branchRepository,
            QuotationRepository quotationRepository) {

        this.customerRepository = customerRepository;
        this.branchRepository = branchRepository;
        this.quotationRepository = quotationRepository;
    }


    // ==========================================
    // GET ALL CUSTOMERS
    // ==========================================

    public List<Customer> getAllCustomers() {

        return customerRepository.findAll();
    }


    // ==========================================
    // GET CUSTOMER BY ID
    // ==========================================

    public Customer getCustomerById(Long id) {

        return customerRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Customer not found"));
    }


    // ==========================================
    // GET CUSTOMERS BY DISTRICT / BRANCH
    // ==========================================

    public List<Customer> getCustomersByBranch(Long branchId) {
        if (branchId == null) {
            return getAllCustomers();
        }
        return customerRepository.findByBranchIdOrderByNameAsc(branchId);
    }

    public List<Customer> searchCustomersByBranch(Long branchId, String name) {
        if (branchId == null) {
            return searchCustomers(name);
        }
        if (name == null || name.trim().isEmpty()) {
            return getCustomersByBranch(branchId);
        }
        return customerRepository.findByBranchIdAndNameContainingIgnoreCaseOrderByNameAsc(branchId, name.trim());
    }

    public List<Customer> getActiveCustomersForBranch(Long branchId) {
        if (branchId == null) {
            return customerRepository.findByActiveTrueOrderByNameAsc();
        }
        return customerRepository.findByBranchIdAndActiveTrueOrderByNameAsc(branchId);
    }


    // ==========================================
    // GET ACTIVE CUSTOMERS
    // ==========================================

    public List<Customer> getActiveCustomers() {

        return customerRepository.findByActiveTrueOrderByNameAsc();
    }


    // ==========================================
    // ADMIN CUSTOMER STATISTICS
    // ==========================================

    public long getTotalCustomerCount() {
        return customerRepository.count();
    }

    public long getActiveCustomerCount() {
        return customerRepository.countByActiveTrue();
    }

    public long getTotalBranchesWithCustomers() {
        return customerRepository.countDistinctBranchesWithCustomers();
    }

    public List<BranchCustomerCountDto> getBranchWiseCustomerCounts() {
        List<Branch> branches = branchRepository.findByActiveTrueOrderByNameAsc();
        return branches.stream()
                .map(b -> new BranchCustomerCountDto(
                        b.getId(),
                        b.getName(),
                        customerRepository.countByBranchId(b.getId())
                ))
                .toList();
    }


    // ==========================================
    // SEARCH CUSTOMERS
    // ==========================================

    public List<Customer> searchCustomers(String name) {

        if (name == null || name.trim().isEmpty()) {
            return getAllCustomers();
        }

        return customerRepository
                .findByNameContainingIgnoreCase(name.trim());
    }


    // ==========================================
    // CREATE CUSTOMER
    // ==========================================

    public Customer createCustomer(
            String name,
            String email,
            String phone,
            String address,
            Long branchId) {

        validateCustomer(
                name,
                phone,
                branchId
        );

        String customerName = TitleCaseUtils.toTitleCase(name.trim());

        String customerEmail =
                email == null
                        ? null
                        : email.trim().toLowerCase();

        String customerPhone =
                phone.trim();

        String customerAddress =
                address == null
                        ? null
                        : TitleCaseUtils.toTitleCase(address.trim());

        Branch branch =
                branchRepository.findById(branchId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "District not found"));


        Customer customer = new Customer();

        customer.setName(customerName);

        customer.setEmail(
                customerEmail != null
                        && !customerEmail.isEmpty()
                        ? customerEmail
                        : null
        );

        customer.setPhone(customerPhone);

        customer.setAddress(
                customerAddress != null
                        && !customerAddress.isEmpty()
                        ? customerAddress
                        : null
        );

        customer.setBranch(branch);

        customer.setActive(true);


        return customerRepository.save(customer);
    }


    // ==========================================
    // CREATE OR UPDATE CUSTOMER FROM QUOTATION
    // ==========================================

    public Customer createOrUpdateForQuotation(
            String name,
            String email,
            String phone,
            String address,
            Long branchId) {

        validateCustomer(name, phone, branchId);

        String customerName = TitleCaseUtils.toTitleCase(name.trim());
        String customerPhone = phone.trim();
        String customerEmail = email == null ? null : email.trim().toLowerCase();
        String customerAddress = address == null ? null : TitleCaseUtils.toTitleCase(address.trim());

        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("District not found"));

        Customer customer = new Customer();
        customer.setName(customerName);
        customer.setPhone(customerPhone);
        customer.setEmail(customerEmail == null || customerEmail.isEmpty() ? null : customerEmail);
        customer.setAddress(customerAddress == null || customerAddress.isEmpty() ? null : customerAddress);
        customer.setBranch(branch);
        customer.setActive(true);

        return customerRepository.save(customer);
    }


    // ==========================================
    // UPDATE CUSTOMER
    // ==========================================

    public Customer updateCustomer(
            Long id,
            String name,
            String email,
            String phone,
            String address,
            Long branchId) {

        Customer customer =
                getCustomerById(id);

        validateCustomer(
                name,
                phone,
                branchId
        );


        String customerEmail =
                email == null
                        ? null
                        : email.trim().toLowerCase();

        String customerPhone =
                phone.trim();

        Branch branch =
                branchRepository.findById(branchId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "District not found"));


        customer.setName(TitleCaseUtils.toTitleCase(name.trim()));

        customer.setEmail(
                customerEmail != null
                        && !customerEmail.isEmpty()
                        ? customerEmail
                        : null
        );

        customer.setPhone(customerPhone);

        customer.setAddress(
                address == null
                        ? null
                        : TitleCaseUtils.toTitleCase(address.trim())
        );

        customer.setBranch(branch);


        return customerRepository.save(customer);
    }

    /**
     * Updates a quotation's customer details without mutating other quotations that share the same customer.
     * If the existing customer is referenced by any quotation outside the current quotation family and any
     * customer field changed, a dedicated Customer record is created for this quotation.
     */
    public Customer saveCustomerForQuotationEdit(
            Customer existingCustomer,
            Quotation quotation,
            String name,
            String phone,
            String email,
            String address,
            Branch branch) {
        return saveCustomerForQuotationEdit(
                customerRepository, quotationRepository,
                existingCustomer, quotation, name, phone, email, address, branch);
    }

    public static Customer saveCustomerForQuotationEdit(
            CustomerRepository customerRepository,
            QuotationRepository quotationRepository,
            Customer existingCustomer,
            Quotation quotation,
            String name,
            String phone,
            String email,
            String address,
            Branch branch) {

        String normalizedName = TitleCaseUtils.toTitleCase(
                CustomerValidationUtils.validateCustomerName(name.trim()));
        String normalizedPhone = CustomerValidationUtils.validateIndianMobileNumber(phone.trim());
        String normalizedEmail = (email != null && !email.trim().isBlank()) ? email.trim().toLowerCase() : null;
        String normalizedAddress = (address != null && !address.trim().isBlank())
                ? TitleCaseUtils.toTitleCase(address.trim()) : null;

        boolean changed = customerDetailsDiffer(
                existingCustomer, normalizedName, normalizedPhone, normalizedEmail, normalizedAddress);

        if (isCustomerSharedOutsideQuotationFamily(quotationRepository, existingCustomer, quotation)) {
            if (!changed) {
                return existingCustomer;
            }
            Customer detached = new Customer();
            detached.setName(normalizedName);
            detached.setPhone(normalizedPhone);
            detached.setEmail(normalizedEmail);
            detached.setAddress(normalizedAddress);
            detached.setBranch(branch != null ? branch : existingCustomer.getBranch());
            detached.setActive(true);
            return customerRepository.save(detached);
        }

        existingCustomer.setName(normalizedName);
        existingCustomer.setPhone(normalizedPhone);
        existingCustomer.setEmail(normalizedEmail);
        existingCustomer.setAddress(normalizedAddress);
        if (branch != null) {
            existingCustomer.setBranch(branch);
        }
        existingCustomer.setActive(true);
        return customerRepository.save(existingCustomer);
    }

    public static boolean customerDetailsDiffer(
            Customer existingCustomer,
            String normalizedName,
            String normalizedPhone,
            String normalizedEmail,
            String normalizedAddress) {
        if (existingCustomer == null) {
            return true;
        }
        return !Objects.equals(safeTrim(existingCustomer.getName()), safeTrim(normalizedName))
                || !Objects.equals(safeTrim(existingCustomer.getPhone()), safeTrim(normalizedPhone))
                || !Objects.equals(safeLower(existingCustomer.getEmail()), safeLower(normalizedEmail))
                || !Objects.equals(safeTrim(existingCustomer.getAddress()), safeTrim(normalizedAddress));
    }

    public static boolean isCustomerSharedOutsideQuotationFamily(
            QuotationRepository quotationRepository,
            Customer customer,
            Quotation quotation) {
        if (customer == null || customer.getId() == null || quotationRepository == null) {
            return false;
        }
        Set<Long> familyIds = new HashSet<>();
        if (quotation != null) {
            if (quotation.getId() != null) {
                familyIds.add(quotation.getId());
            }
            Quotation root = quotation.getParent() != null ? quotation.getParent() : quotation;
            if (root.getId() != null) {
                familyIds.add(root.getId());
            }
            if (root.getChildQuotations() != null) {
                for (Quotation child : root.getChildQuotations()) {
                    if (child != null && child.getId() != null) {
                        familyIds.add(child.getId());
                    }
                }
            }
        }
        List<Quotation> linkedQuotations = quotationRepository.findByCustomerIdOrderByCreatedAtDesc(customer.getId());
        if (linkedQuotations == null) {
            return false;
        }
        for (Quotation linked : linkedQuotations) {
            if (linked != null && linked.getId() != null && !familyIds.contains(linked.getId())) {
                return true;
            }
        }
        return false;
    }

    private static String safeTrim(String s) {
        if (s == null) return "";
        String t = s.trim();
        return t.isEmpty() ? "" : t;
    }

    private static String safeLower(String s) {
        String t = safeTrim(s);
        return t.isEmpty() ? "" : t.toLowerCase();
    }


    // ==========================================
    // ACTIVATE / DEACTIVATE
    // ==========================================

    public void toggleCustomerStatus(Long id) {

        Customer customer =
                getCustomerById(id);

        customer.setActive(
                !Boolean.TRUE.equals(
                        customer.getActive())
        );

        customerRepository.save(customer);
    }

    public void deleteCustomer(Long id) {

        Customer customer = getCustomerById(id);

        long quotationCount =
                quotationRepository.countByCustomerId(id);

        if (quotationCount > 0) {
            throw new IllegalStateException(
                    "This customer has " + quotationCount
                            + " linked quotation(s). "
                            + "Please deactivate the customer instead."
            );
        }

        customerRepository.delete(customer);
    }


    // ==========================================
    // VALIDATION
    // ==========================================

    private void validateCustomer(
            String name,
            String phone,
            Long branchId) {

        CustomerValidationUtils.validateCustomerName(name);
        CustomerValidationUtils.validateIndianMobileNumber(phone);

        if (branchId == null) {

            throw new IllegalArgumentException(
                    "District is required");
        }
    }
}