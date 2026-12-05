package com.office.supplies.repository.hibernate.entity;

/* REST flow: JPA Entity для таблицы supply_requests: Hibernate-репозиторий создаёт/читает этот объект, а Hibernate сопоставляет его поля со столбцами БД. */

import com.office.supplies.model.RequestStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "supply_requests")
public class HibernateSupplyRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private HibernateEmployeeEntity employee;

    @Column(name = "request_date", nullable = false)
    private LocalDate requestDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status;

    @Column(length = 1000)
    private String comment;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<HibernateSupplyItemEntity> items = new ArrayList<>();

    protected HibernateSupplyRequestEntity() {
    }

    public HibernateSupplyRequestEntity(HibernateEmployeeEntity employee, LocalDate requestDate,
                                        RequestStatus status, String comment) {
        this.employee = employee;
        this.requestDate = requestDate;
        this.status = status;
        this.comment = comment;
    }

    public long getId() {
        return id;
    }

    public HibernateEmployeeEntity getEmployee() {
        return employee;
    }

    public LocalDate getRequestDate() {
        return requestDate;
    }

    public void setRequestDate(LocalDate requestDate) {
        this.requestDate = requestDate;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public List<HibernateSupplyItemEntity> getItems() {
        return items;
    }

    public void addItem(HibernateSupplyItemEntity item) {
        items.add(item);
        item.setRequest(this);
    }
}
