package com.ecommerce.dao;

import java.util.List;

import jakarta.persistence.PersistenceException;

import com.ecommerce.dao.interfaces.PermissionDaoInterface;
import com.ecommerce.models.auth.UserTypePermission;
import com.ecommerce.util.DataAccessException;
import com.ecommerce.util.Transactions;

/** {@link PermissionDaoInterface} using Hibernate. */
public class PermissionDao implements PermissionDaoInterface {

    @Override
    public List<UserTypePermission> findAll() {
        try {
            return Transactions.read(_session -> _session.createQuery("FROM UserTypePermission", UserTypePermission.class).list());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the permissions", _exception);
        }
    }

    @Override
    public long count() {
        try {
            return Transactions.read(_session ->
                    _session.createQuery("SELECT count(r) FROM UserTypePermission r", Long.class).getSingleResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not count the permissions", _exception);
        }
    }

    @Override
    public void save(UserTypePermission row) {
        try {
            Transactions.write(_session -> {
                _session.persist(row);
                return null;
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not save permission " + row.getPermission() + " for " + row.getUserType(), _exception);
        }
    }

    @Override
    public void delete(UserTypePermission row) {
        try {
            Transactions.write(_session -> {
                _session.remove(row);
                return null;
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not delete permission " + row.getPermission() + " for " + row.getUserType(), _exception);
        }
    }
}
