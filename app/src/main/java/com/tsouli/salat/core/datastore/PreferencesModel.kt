package com.tsouli.salat.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tsouli.salat.core.database.SalatDb
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@HiltViewModel
class PreferencesModel @Inject constructor(private val store: DataStore<Preferences>, val db:SalatDb, val book:com.tsouli.salat.feature.Book, val library:com.tsouli.salat.feature.library.Library):ViewModel() {
    val preferences = store.data.stateIn(viewModelScope,SharingStarted.Eagerly,null)
    fun increment(key:String,limit:Int){
        val k=stringPreferencesKey(key)
        viewModelScope.launch{store.edit{p->p[k]=((p[k]?.toIntOrNull()?:0)+1).coerceAtMost(limit).toString()}}
    }
    fun update(values:Map<String,String>){
        viewModelScope.launch{store.edit{p->values.forEach{(k,v)->p[stringPreferencesKey(k)]=v}}}
    }
    fun removeKey(key:String) { viewModelScope.launch { store.edit { it.remove(stringPreferencesKey(key)) } } }
    fun save(key:String,value:Any) {
        viewModelScope.launch { store.edit { it[stringPreferencesKey(key)]=value.toString() } }
    }
}
fun Preferences.value(name:String,default:String="")=this[stringPreferencesKey(name)]?:default



